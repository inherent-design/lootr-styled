package design.inherent.lootr_styled.resources;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class PreviewAnimationTest {
  private static final Set<String> PROPERTIES = Set.of("lid.rx", "hinge.rx", "latch.ty");

  private static PreviewAnimation animation(String expression) {
    return new PreviewAnimation(
        List.of(new PreviewAnimation.Line("hinge.rx", expression)), PROPERTIES);
  }

  private static final class Parts implements PreviewAnimation.Parts {
    final Map<String, Double> values = new HashMap<>();

    public double get(String name) {
      return values.getOrDefault(name, 0.0);
    }

    public void set(String name, double value) {
      values.put(name, value);
    }
  }

  @Test
  void orderedVariablesRetainStateOnlyWithinTheirOwnSession() {
    var program =
        new PreviewAnimation(
            List.of(
                new PreviewAnimation.Line("var.time", "var.time + frame_time"),
                new PreviewAnimation.Line("varb.open", "lid.rx < 0"),
                new PreviewAnimation.Line(
                    "hinge.rx", "if(varb.open, -torad(60)*min(1,var.time), 0)"),
                new PreviewAnimation.Line("latch.ty", "frame_counter")),
            PROPERTIES);
    var session = program.session();
    var parts = new Parts();
    parts.values.put("lid.rx", -1.0);
    session.sample(parts, .25);
    assertEquals(-Math.PI / 12, parts.get("hinge.rx"), 1e-12);
    session.sample(parts, .25);
    assertEquals(-Math.PI / 6, parts.get("hinge.rx"), 1e-12);
    assertEquals(1, parts.get("latch.ty"));
    program.session().sample(parts, .25);
    assertEquals(-Math.PI / 12, parts.get("hinge.rx"), 1e-12);
    session.reset();
    session.sample(parts, .25);
    assertEquals(-Math.PI / 12, parts.get("hinge.rx"), 1e-12);
    assertEquals(0, parts.get("latch.ty"));
    parts.values.put("lid.rx", 0.0);
    session.sample(parts, .25);
    assertEquals(0, parts.get("hinge.rx"));
  }

  @Test
  void arithmeticBooleanPrecedenceAndLazyBranchesFollowDeclaredExpressions() {
    var parts = new Parts();
    animation("if(1+2*3 == 7 && !false, pow(2,3)+cos(pi), 1/0)").session().sample(parts, .05);
    assertEquals(7, parts.get("hinge.rx"));
    animation("if(false, 1/0, false, 2/0, clamp(-2 + 9%4, 0, 1))").session().sample(parts, 0);
    assertEquals(0, parts.get("hinge.rx"));
    animation("if(true || 1/0, -2*3 + 1e-2, 0)").session().sample(parts, 0);
    assertEquals(-5.99, parts.get("hinge.rx"), 1e-12);
  }

  @Test
  void unsupportedInputsFunctionsMalformedProgramsAndUnboundedWorkAreRefused() {
    for (var expression :
        List.of(
            "health",
            "random()",
            "time",
            "lid.unknown",
            "1;2",
            "if(1,2)",
            "sin(1,2)",
            "1..2",
            "1+",
            "(".repeat(70) + "1" + ")".repeat(70),
            "!".repeat(100) + "true"))
      assertThrows(IllegalArgumentException.class, () -> animation(expression), expression);
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new PreviewAnimation(
                List.of(new PreviewAnimation.Line("world.time", "1")), PROPERTIES));
    var parts = new Parts();
    assertThrows(
        IllegalArgumentException.class, () -> animation("1/0").session().sample(parts, .05));
    assertThrows(IllegalArgumentException.class, () -> animation("1").session().sample(parts, -1));
    assertThrows(
        IllegalArgumentException.class, () -> animation("1").session().sample(parts, Double.NaN));
  }
}
