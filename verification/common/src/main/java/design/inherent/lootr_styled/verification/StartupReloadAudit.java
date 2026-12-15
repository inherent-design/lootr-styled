package design.inherent.lootr_styled.verification;

/** Passive native pass counting; no request interception or injected success. */
public final class StartupReloadAudit {
  private static final java.util.concurrent.atomic.AtomicInteger passes =
      new java.util.concurrent.atomic.AtomicInteger();

  private StartupReloadAudit() {}

  public static void started() {
    passes.incrementAndGet();
  }

  public static int passes() {
    return passes.get();
  }
}
