package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.reform.owner.CommitReceipt;
import org.junit.jupiter.api.Test;

final class StyleSaveSummaryTest {
  @Test
  void applicationNeverTurnsAnUnchangedOrUnknownSaveIntoSaved() {
    assertEquals(
        "Settings unchanged; appearance reloaded",
        StyleSaveSummary.describe(
            CommitReceipt.Persistence.UNCHANGED, StyleApplication.State.APPLIED));
    assertEquals(
        "Settings saved; resource reload failed",
        StyleSaveSummary.describe(CommitReceipt.Persistence.SAVED, StyleApplication.State.FAILED));
    assertEquals(
        "Settings saved; resource reload needs review",
        StyleSaveSummary.describe(CommitReceipt.Persistence.SAVED, StyleApplication.State.REFUSED));
    assertEquals(
        "Settings saved; reload outcome unknown",
        StyleSaveSummary.describe(
            CommitReceipt.Persistence.SAVED, StyleApplication.State.CANCELLED));
    assertEquals(
        "Save not confirmed; reload outcome unknown",
        StyleSaveSummary.describe(
            CommitReceipt.Persistence.UNKNOWN, StyleApplication.State.UNKNOWN));
  }
}
