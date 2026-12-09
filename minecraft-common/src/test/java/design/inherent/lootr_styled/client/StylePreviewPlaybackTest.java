package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.minecraft.client.PreviewFrameBatch;
import design.inherent.reform.presentation.graphics.GraphicFrameQueue;
import design.inherent.reform.validation.Issue;
import design.inherent.reform.validation.ValidationReport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class StylePreviewPlaybackTest {
  private static PreviewFrameBatch.Outcome refused(String code) {
    return new PreviewFrameBatch.Outcome(
        GraphicFrameQueue.Admission.REFUSED,
        25,
        new ValidationReport(List.of(Issue.error(code, FieldPath.ROOT, "Actual refusal")), true));
  }

  @Test
  void joiningOrLeavingCandidateCanBeFreshlySampled() {
    var a = new Object();
    var b = new Object();
    var before = Map.of("current", a);
    var after = Map.of("current", a, "selected", b);
    var outcome = refused("preview.frame_branches");
    assertTrue(StylePreviewPlayback.canResampleMembership(outcome, before, after, Map.of()));
    assertTrue(StylePreviewPlayback.canResampleMembership(outcome, after, before, Map.of()));
  }

  @Test
  void samePortBasisGetsOnlyOneLaterAttemptAndANewCandidateGetsItsOwnBasis() {
    var a = new Object();
    var b = new Object();
    var ports = Map.of("current", a);
    var newPorts = Map.of("current", a, "selected", b);
    var outcome = refused("preview.frame_branches");
    assertTrue(StylePreviewPlayback.canResampleMembership(outcome, ports, ports, Map.of()));
    assertFalse(StylePreviewPlayback.canResampleMembership(outcome, ports, ports, ports));
    assertTrue(StylePreviewPlayback.canResampleMembership(outcome, ports, newPorts, ports));
    assertFalse(StylePreviewPlayback.canResampleMembership(outcome, newPorts, newPorts, newPorts));
  }

  @Test
  void LosingOrReplacingTheBaselineAndUnknownBranchesAreNotResamplePermission() {
    var a = new Object();
    var before = Map.of("current", a);
    for (var after :
        List.of(
            Map.<String, Object>of(),
            Map.of("selected", new Object()),
            Map.of("current", new Object()),
            Map.of("current", a, "foreign", new Object())))
      assertFalse(
          StylePreviewPlayback.canResampleMembership(
              refused("preview.frame_branches"), before, after, Map.of()));
  }

  @Test
  void OtherOrUnknownRefusalsAndPostAdmissionReportsCannotBeRetried() {
    var ports = Map.of("current", new Object());
    for (String code :
        List.of("preview.frame_stamp", "preview.frame_phase", "ui.read_denied", "unknown"))
      assertFalse(
          StylePreviewPlayback.canResampleMembership(refused(code), ports, ports, Map.of()));
    var report = refused("preview.frame_branches").report();
    for (var outcome :
        List.of(
            new PreviewFrameBatch.Outcome(GraphicFrameQueue.Admission.ADMITTED, 25, report),
            new PreviewFrameBatch.Outcome(GraphicFrameQueue.Admission.DEFERRED, 25, report),
            new PreviewFrameBatch.Outcome(
                GraphicFrameQueue.Admission.REFUSED,
                25,
                new ValidationReport(report.issues(), false)),
            new PreviewFrameBatch.Outcome(
                GraphicFrameQueue.Admission.REFUSED, 25, ValidationReport.VALID),
            new PreviewFrameBatch.Outcome(
                GraphicFrameQueue.Admission.REFUSED,
                25,
                report.and(refused("ui.read_denied").report()))))
      assertFalse(StylePreviewPlayback.canResampleMembership(outcome, ports, ports, Map.of()));
  }
}
