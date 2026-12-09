package design.inherent.lootr_styled;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Required settings-library admission, before the client registers owners or effects. */
public final class ReformRuntime {
  public static final String RESOURCE = "/lootr-styled-reform.properties";
  private static final Pattern STABLE =
      Pattern.compile(
          "(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(?:\\+[0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*)?");
  private static final Pattern DEVELOPMENT =
      Pattern.compile(
          "(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)-(?:dev|rc)\\.(0|[1-9][0-9]*)");

  private ReformRuntime() {}

  public record Policy(
      String baseline, String minimum, String maximumExclusive, Set<String> development) {
    public Policy {
      Objects.requireNonNull(baseline);
      development = Set.copyOf(development);
      if (stable(minimum) == null
          || stable(maximumExclusive) == null
          || compare(minimum, maximumExclusive) >= 0)
        throw new IllegalArgumentException("Invalid re:form stable admission bounds");
      if (stable(baseline) == null && !development.contains(baseline))
        throw new IllegalArgumentException(
            "Engineering candidate needs an explicit development exception");
      if (stable(baseline) != null && !within(baseline, minimum, maximumExclusive))
        throw new IllegalArgumentException("Engineering baseline must belong to the API family");
      for (String version : development) {
        if (!DEVELOPMENT.matcher(version).matches()
            || !within(version.split("-", 2)[0], minimum, maximumExclusive))
          throw new IllegalArgumentException(
              "Development exception must name an exact candidate in the API family");
      }
    }

    public boolean admits(String version) {
      if (version == null || version.length() > 160) return false;
      return development.contains(version)
          || stable(version) != null && within(version, minimum, maximumExclusive);
    }

    public String description() {
      return "stable re:form >= "
          + minimum
          + " and < "
          + maximumExclusive
          + (development.isEmpty()
              ? "; no development candidates"
              : "; exact development exceptions " + development.stream().sorted().toList());
    }

    public void start(Optional<String> installed, Runnable registration) {
      String actual = installed.orElse("missing");
      if (!admits(actual))
        throw new IllegalStateException(
            "[reform.runtime_refused] Lootr: Styled cannot start its required settings integration: installed re:form "
                + printable(actual)
                + "; requires "
                + description()
                + ". Build/test baseline: "
                + baseline
                + ". Install a compatible re:form for this Minecraft target and loader, or restore the prior compatible mod pair. Disabling Fresh Objects cannot bypass this required dependency. No settings registration was entered.");
      System.getLogger(ReformRuntime.class.getName())
          .log(
              System.Logger.Level.INFO,
              "[reform.runtime_admitted] Installed re:form {0}; {1}; build/test baseline {2}. Admission permits an attempt and does not verify this installed artifact.",
              actual,
              description(),
              baseline);
      try {
        registration.run();
      } catch (LinkageError failure) {
        throw new IllegalStateException(
            "[reform.linkage_failed] Client initialization stopped after admitting re:form "
                + printable(actual)
                + ". Build/test baseline: "
                + baseline
                + ". The original linkage error identifies the failed contract and may concern another dependency. Registration may have begun; no rollback or optional fallback is claimed. Stop this launch, inspect that cause, and restore the compatible dependency set before restarting.",
            failure);
      }
    }
  }

  public static Policy read(InputStream input) throws IOException {
    if (input == null) throw new IOException("Missing packaged re:form admission policy");
    var values = new Properties();
    values.load(input);
    String exceptions = values.getProperty("development");
    if (!values
        .stringPropertyNames()
        .equals(Set.of("baseline", "minimum", "maximumExclusive", "development")))
      throw new IOException("Incomplete or unexpected packaged re:form admission policy");
    return new Policy(
        values.getProperty("baseline"),
        values.getProperty("minimum"),
        values.getProperty("maximumExclusive"),
        exceptions.isEmpty()
            ? Set.of()
            : Arrays.stream(exceptions.split(",", -1)).collect(Collectors.toUnmodifiableSet()));
  }

  public static void start(Optional<String> installed, Runnable registration) {
    final Policy policy;
    try (var input = ReformRuntime.class.getResourceAsStream(RESOURCE)) {
      policy = read(input);
    } catch (IOException | IllegalArgumentException failure) {
      throw new IllegalStateException(
          "[reform.policy_invalid] Lootr: Styled cannot read its required re:form policy. Reinstall the matching official Styled artifact; no settings registration was entered.",
          failure);
    }
    policy.start(installed, registration);
  }

  private static int[] stable(String value) {
    if (value == null || value.length() > 160) return null;
    var match = STABLE.matcher(value);
    if (!match.matches()) return null;
    try {
      return new int[] {
        Integer.parseInt(match.group(1)),
        Integer.parseInt(match.group(2)),
        Integer.parseInt(match.group(3))
      };
    } catch (NumberFormatException failure) {
      return null;
    }
  }

  private static int compare(String left, String right) {
    int[] a = Objects.requireNonNull(stable(left)), b = Objects.requireNonNull(stable(right));
    for (int i = 0; i < 3; i++) {
      int result = Integer.compare(a[i], b[i]);
      if (result != 0) return result;
    }
    return 0;
  }

  private static boolean within(String version, String minimum, String maximum) {
    return compare(version, minimum) >= 0 && compare(version, maximum) < 0;
  }

  private static String printable(String value) {
    String bounded = value.length() <= 160 ? value : value.substring(0, 160) + "...";
    return bounded.replaceAll("[\\p{Cntrl}]", "?");
  }
}
