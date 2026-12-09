package design.inherent.lootr_styled.client;

import design.inherent.reform.owner.CommitReceipt;

/** Persistence and application remain independent observations in the short result. */
final class StyleSaveSummary {
  private StyleSaveSummary() {}

  static String describe(
      CommitReceipt.Persistence persistence, StyleApplication.State application) {
    String saved =
        switch (persistence) {
          case SAVED -> "Settings saved";
          case UNCHANGED -> "Settings unchanged";
          default -> "Save not confirmed";
        };
    String applied =
        switch (application) {
          case APPLIED -> "appearance reloaded";
          case FAILED -> "resource reload failed";
          case REFUSED -> "resource reload needs review";
          case CANCELLED, UNKNOWN -> "reload outcome unknown";
          default -> "reload not confirmed";
        };
    return saved + "; " + applied;
  }
}
