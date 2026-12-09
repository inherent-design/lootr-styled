package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.graphics.GraphicLedger;
import design.inherent.reform.presentation.graphics.GraphicLimits;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class StyleChestPlaybackTest {
  private static final GraphicLimits LIMITS =
      new GraphicLimits(16L << 20, 32L << 20, 16L << 20, 256, 128L << 20);

  @Test
  void genuineNativeSamplesShareOneBoundedOwnerAndRetireIndependently() throws Exception {
    var input = NativeChestPreviewTest.input(false, false, 0);
    var ledger = new GraphicLedger(LIMITS);
    var owner = StyleChestPlayback.prepare(input, ledger, () -> {});
    var capacity = owner.capacity();
    assertTrue(capacity.vertices() > 0);
    assertThrows(IllegalArgumentException.class, () -> owner.sample(2, .05));
    long ownerBytes = ledger.state().bytes();
    var closedPose = owner.sample(0, 0);
    var openPose = owner.sample(.5f, .05);
    capacity.require(openPose.mesh());
    assertEquals(ownerBytes + 2 * capacity.geometryBytes(), ledger.state().bytes());
    assertEquals(3, ledger.state().resources());
    assertEquals(
        NativeChestPreview.bake(input.withLid(.5f), LIMITS, () -> {}).vertices(),
        openPose.mesh().vertices());
    assertNotEquals(closedPose.mesh().vertices(), openPose.mesh().vertices());
    owner.close();
    assertEquals(2 * capacity.geometryBytes(), ledger.state().bytes());
    assertThrows(CancellationException.class, () -> owner.sample(0, .05));
    assertFalse(openPose.mesh().isEmpty(), "Retiring the owner cannot refund a held CPU sample");
    closedPose.close();
    openPose.close();
    openPose.close();
    owner.close();
    assertThrows(IllegalStateException.class, openPose::mesh);
    assertEquals(0, ledger.state().bytes());
    assertEquals(0, ledger.state().resources());
  }

  @Test
  void siblingsShareTheActualAggregateAndRefusalPreservesTheValidSession() throws Exception {
    var input = NativeChestPreviewTest.input(false, false, 0);
    var aggregate = new GraphicLedger(LIMITS);
    try (var first = StyleChestPlayback.prepare(input, aggregate.child(LIMITS), () -> {});
        var second = StyleChestPlayback.prepare(input, aggregate.child(LIMITS), () -> {})) {
      assertEquals(first.capacity(), second.capacity());
      long retained = aggregate.state().bytes();
      long leave = first.capacity().geometryBytes() - 1;
      try (var blocker = aggregate.reserve(LIMITS.nativeBytes() - retained - leave, 1)) {
        assertNotNull(blocker);
        assertThrows(PolicyRefusal.class, () -> first.sample(.5f, .05));
        assertEquals(retained + LIMITS.nativeBytes() - retained - leave, aggregate.state().bytes());
      }
      try (var pose = first.sample(.5f, .05)) {
        assertFalse(pose.mesh().isEmpty());
      }
      assertEquals(retained, aggregate.state().bytes());
    }
    assertEquals(0, aggregate.state().bytes());
  }

  @Test
  void repeatedAndBackwardPhasesUseTheSameNativePoseRegardlessOfCallHistory() throws Exception {
    var ledger = new GraphicLedger(LIMITS);
    var input = NativeChestPreviewTest.input(false, false, 0);
    try (var owner = StyleChestPlayback.prepare(input, ledger, () -> {})) {
      var phase =
          new design.inherent.lootr_styled.resources.PreviewPlayback.Sample(
              3, 4, .25f, .325f, false);
      try (var first = owner.phase(phase)) {
        try (var later =
            owner.phase(
                new design.inherent.lootr_styled.resources.PreviewPlayback.Sample(20, 1, true))) {
          assertNotEquals(first.mesh().vertices(), later.mesh().vertices());
        }
        try (var again = owner.phase(phase)) {
          assertEquals(first.mesh().vertices(), again.mesh().vertices());
        }
      }
    }
    assertEquals(0, ledger.state().bytes());
  }

  @Test
  void latePreparationCancellationReleasesAllOwnedPayload() throws Exception {
    var ledger = new GraphicLedger(LIMITS);
    var calls = new int[1];
    assertThrows(
        CancellationException.class,
        () ->
            StyleChestPlayback.prepare(
                NativeChestPreviewTest.input(false, false, 0),
                ledger,
                () -> {
                  if (++calls[0] == 2)
                    throw new CancellationException("retired during preparation");
                }));
    assertEquals(0, ledger.state().bytes());
    assertEquals(0, ledger.state().resources());
  }
}
