package design.inherent.lootr_styled.verification;

import design.inherent.reform.minecraft.client.ClientEditingWorkflow;

/** One exact workflow fails after its real retirement has completed. */
public final class WorkflowCloseFault {
  private static final RuntimeException FAILURE =
      new IllegalStateException("Injected post-workflow-retirement failure");
  private static ClientEditingWorkflow target;
  private static int injected;

  private WorkflowCloseFault() {}

  static void arm(ClientEditingWorkflow workflow) {
    if (target != null) throw new IllegalStateException("Workflow close fault already armed");
    target = workflow;
  }

  public static void afterRetirement(Object workflow) {
    if (workflow == target) {
      target = null;
      injected++;
      throw FAILURE;
    }
  }

  static int injected() {
    return injected;
  }

  static boolean caused(Throwable failure) {
    for (int depth = 0; failure != null && depth < 16; depth++, failure = failure.getCause()) {
      if (failure == FAILURE) return true;
    }
    return false;
  }
}
