package design.inherent.lootr_styled.verification;

/** Counts the actual product capture delegate, without replacing its target or result. */
public final class DeveloperInspectionAudit {
  private static int calls;

  private DeveloperInspectionAudit() {}

  static void begin() {
    calls = 0;
  }

  public static void invoked() {
    calls++;
  }

  static int calls() {
    return calls;
  }
}
