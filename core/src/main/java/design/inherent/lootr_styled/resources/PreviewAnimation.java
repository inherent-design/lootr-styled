package design.inherent.lootr_styled.resources;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Bounded evaluation of captured CEM pose expressions. No world, reflection, scripts, randomness,
 * global variables, or resource access is available to an expression. Each session owns its vars.
 */
public final class PreviewAnimation {
  public record Line(String target, String expression) {}

  public interface Parts {
    double get(String property);

    void set(String property, double value);
  }

  private record Assignment(String target, Expression expression) {}

  @FunctionalInterface
  private interface Expression {
    double evaluate(Function<String, Double> values);
  }

  private final List<Assignment> assignments;

  public PreviewAnimation(List<Line> lines, Set<String> properties) {
    Objects.requireNonNull(properties);
    if (lines.size() > 512) throw new IllegalArgumentException("Too many preview animation lines");
    var compiled = new ArrayList<Assignment>();
    for (var line : lines) {
      if (!variable(line.target()) && !properties.contains(line.target()))
        throw new IllegalArgumentException("Unsupported animation target: " + line.target());
      compiled.add(
          new Assignment(line.target(), new Parser(line.expression(), properties).parse()));
    }
    assignments = List.copyOf(compiled);
  }

  public Session session() {
    return new Session();
  }

  public final class Session {
    private final Map<String, Double> variables = new HashMap<>();
    private long frame;

    private Session() {}

    /** Restart this preview-local reference timeline without reparsing captured expressions. */
    public void reset() {
      variables.clear();
      frame = 0;
    }

    /**
     * One deterministic sample; callers control physical pose, time, and reset by session lifetime.
     */
    public void sample(Parts parts, double seconds) {
      if (!Double.isFinite(seconds) || seconds < 0 || seconds > 1)
        throw new IllegalArgumentException(
            "Preview sample duration must be between zero and one second");
      long currentFrame = frame++;
      Function<String, Double> values =
          name ->
              switch (name) {
                case "pi" -> Math.PI;
                case "true" -> 1.0;
                case "false", "is_hovered" -> 0.0;
                case "frame_time" -> seconds;
                case "frame_counter" -> (double) currentFrame;
                default ->
                    variable(name) ? variables.getOrDefault(name, 0.0) : finite(parts.get(name));
              };
      for (var assignment : assignments) {
        double value = finite(assignment.expression().evaluate(values));
        if (assignment.target().startsWith("varb.")) value = truth(value) ? 1 : 0;
        if (variable(assignment.target())) variables.put(assignment.target(), value);
        else parts.set(assignment.target(), value);
      }
    }
  }

  private static boolean variable(String name) {
    return name.matches("varb?\\.[A-Za-z_][A-Za-z0-9_]{0,63}");
  }

  private static double finite(double value) {
    if (!Double.isFinite(value) || Math.abs(value) > 1.0e9)
      throw new IllegalArgumentException("Preview animation produced an invalid value");
    return value;
  }

  private static boolean truth(double value) {
    return value != 0;
  }

  private static final class Parser {
    private final String source;
    private final Set<String> properties;
    private int offset, depth, nodes;

    Parser(String source, Set<String> properties) {
      this.source = Objects.requireNonNull(source);
      this.properties = properties;
      if (source.isBlank() || source.length() > 8192)
        throw new IllegalArgumentException("Preview animation expression exceeds its text limit");
    }

    Expression parse() {
      var value = expression(0);
      space();
      if (offset != source.length()) throw invalid("Unexpected input");
      return value;
    }

    Expression expression(int minimum) {
      if (++depth > 64) throw invalid("Expression is too deep");
      try {
        Expression left = primary();
        while (true) {
          space();
          String operator = operator();
          int priority = priority(operator);
          if (priority < minimum) break;
          offset += operator.length();
          Expression before = left, right = expression(priority + 1);
          charge();
          left = values -> binary(operator, before, right, values);
        }
        return left;
      } finally {
        depth--;
      }
    }

    Expression primary() {
      space();
      charge();
      if (take("-")) {
        var value = expression(6);
        return values -> -value.evaluate(values);
      }
      if (take("+")) return expression(6);
      if (take("!")) {
        var value = expression(6);
        return values -> truth(value.evaluate(values)) ? 0 : 1;
      }
      if (take("(")) {
        var value = expression(0);
        require(")");
        return value;
      }
      if (offset >= source.length()) throw invalid("Missing value");
      char start = source.charAt(offset);
      if (Character.isDigit(start) || start == '.') {
        int begin = offset++;
        while (offset < source.length()
            && (Character.isDigit(source.charAt(offset)) || source.charAt(offset) == '.')) offset++;
        if (offset < source.length()
            && (source.charAt(offset) == 'e' || source.charAt(offset) == 'E')) {
          offset++;
          if (offset < source.length()
              && (source.charAt(offset) == '+' || source.charAt(offset) == '-')) offset++;
          while (offset < source.length() && Character.isDigit(source.charAt(offset))) offset++;
        }
        final double value;
        try {
          value = finite(Double.parseDouble(source.substring(begin, offset)));
        } catch (NumberFormatException bad) {
          throw invalid("Invalid number");
        }
        return values -> value;
      }
      if (!Character.isLetter(start) && start != '_') throw invalid("Expected a value");
      int begin = offset++;
      while (offset < source.length()) {
        char next = source.charAt(offset);
        if (!Character.isLetterOrDigit(next) && next != '_' && next != '.') break;
        offset++;
      }
      String name = source.substring(begin, offset);
      if (take("(")) {
        var arguments = new ArrayList<Expression>();
        if (!take(")")) {
          do {
            arguments.add(expression(0));
          } while (take(","));
          require(")");
        }
        return function(name, List.copyOf(arguments));
      }
      if (!variable(name)
          && !properties.contains(name)
          && !Set.of("pi", "true", "false", "frame_time", "frame_counter", "is_hovered")
              .contains(name)) throw invalid("Unsupported animation input: " + name);
      return values -> values.apply(name);
    }

    private Expression function(String name, List<Expression> args) {
      int count = args.size();
      if (name.equals("if")) {
        if (count < 3 || count % 2 != 1)
          throw invalid("if requires condition/value pairs and a fallback");
        return values -> {
          for (int i = 0; i < count - 1; i += 2)
            if (truth(args.get(i).evaluate(values))) return args.get(i + 1).evaluate(values);
          return args.get(count - 1).evaluate(values);
        };
      }
      int arity =
          switch (name) {
            case "sin",
                "cos",
                "tan",
                "asin",
                "acos",
                "atan",
                "abs",
                "sqrt",
                "floor",
                "ceil",
                "round",
                "torad",
                "todeg" ->
                1;
            case "pow", "atan2" -> 2;
            case "clamp" -> 3;
            case "min", "max" -> count >= 2 ? count : -1;
            default -> -1;
          };
      if (arity < 0 || count != arity) throw invalid("Unsupported function or arguments: " + name);
      return values -> {
        double x = args.get(0).evaluate(values);
        return switch (name) {
          case "sin" -> Math.sin(x);
          case "cos" -> Math.cos(x);
          case "tan" -> Math.tan(x);
          case "asin" -> Math.asin(x);
          case "acos" -> Math.acos(x);
          case "atan" -> Math.atan(x);
          case "abs" -> Math.abs(x);
          case "sqrt" -> Math.sqrt(x);
          case "floor" -> Math.floor(x);
          case "ceil" -> Math.ceil(x);
          case "round" -> Math.floor(x + .5);
          case "torad" -> Math.toRadians(x);
          case "todeg" -> Math.toDegrees(x);
          case "pow" -> Math.pow(x, args.get(1).evaluate(values));
          case "atan2" -> Math.atan2(x, args.get(1).evaluate(values));
          case "clamp" ->
              Math.max(args.get(1).evaluate(values), Math.min(args.get(2).evaluate(values), x));
          case "min", "max" -> {
            double result = x;
            for (int i = 1; i < count; i++)
              result =
                  name.equals("min")
                      ? Math.min(result, args.get(i).evaluate(values))
                      : Math.max(result, args.get(i).evaluate(values));
            yield result;
          }
          default -> throw new AssertionError(name);
        };
      };
    }

    private String operator() {
      for (var candidate :
          List.of("||", "&&", "==", "!=", "<=", ">=", "+", "-", "*", "/", "%", "<", ">"))
        if (source.startsWith(candidate, offset)) return candidate;
      return "";
    }

    private static int priority(String operator) {
      return switch (operator) {
        case "||" -> 0;
        case "&&" -> 1;
        case "==", "!=" -> 2;
        case "<", ">", "<=", ">=" -> 3;
        case "+", "-" -> 4;
        case "*", "/", "%" -> 5;
        default -> -1;
      };
    }

    private boolean take(String token) {
      space();
      if (!source.startsWith(token, offset)) return false;
      offset += token.length();
      return true;
    }

    private void require(String token) {
      if (!take(token)) throw invalid("Expected " + token);
    }

    private void space() {
      while (offset < source.length() && Character.isWhitespace(source.charAt(offset))) offset++;
    }

    private void charge() {
      if (++nodes > 2048) throw invalid("Expression exceeds its operation limit");
    }

    private IllegalArgumentException invalid(String reason) {
      return new IllegalArgumentException(reason + " at character " + offset);
    }
  }

  private static double binary(
      String operator, Expression left, Expression right, Function<String, Double> values) {
    double x = left.evaluate(values);
    if (operator.equals("&&")) return truth(x) && truth(right.evaluate(values)) ? 1 : 0;
    if (operator.equals("||")) return truth(x) || truth(right.evaluate(values)) ? 1 : 0;
    double y = right.evaluate(values);
    return switch (operator) {
      case "+" -> x + y;
      case "-" -> x - y;
      case "*" -> x * y;
      case "/" -> x / y;
      case "%" -> x % y;
      case "==" -> x == y ? 1 : 0;
      case "!=" -> x != y ? 1 : 0;
      case "<" -> x < y ? 1 : 0;
      case ">" -> x > y ? 1 : 0;
      case "<=" -> x <= y ? 1 : 0;
      case ">=" -> x >= y ? 1 : 0;
      default -> throw new AssertionError(operator);
    };
  }
}
