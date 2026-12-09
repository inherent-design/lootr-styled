package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.resources.PreviewPlayback;
import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.presentation.graphics.*;
import design.inherent.reform.reference.ReferenceStamp;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class StyleChangingChestTest {
  private static final GraphicLimits LIMITS =
      new GraphicLimits(16L << 20, 32L << 20, 16L << 20, 256, 128L << 20);

  private static LoadedGraphicRequest.Stamp stamp() {
    return new LoadedGraphicRequest.Stamp(
        DocumentId.parse("test:applied"),
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        new ReferenceStamp(
            UUID.randomUUID(), DocumentId.parse("test:resources"), UUID.randomUUID(), "captured"));
  }

  @Test
  void frozenTexturesAndOneEnvelopeServeGenuineNativeCycleAndFractionalPoses() throws Exception {
    var ledger = new GraphicLedger(LIMITS);
    var input = NativeChestPreviewTest.input(false, false, 0);
    var prepared = StyleChangingChest.prepare(input, stamp(), ledger, () -> {});
    var data = prepared.data();
    assertSame(data.stamp(), prepared.owner().stamp());
    var pixels = data.textures().get(NativeChestPreview.MATERIAL);
    assertNotNull(pixels);
    long retained = ledger.state().bytes();
    try (var owner = prepared.owner()) {
      for (int i = 0; i < PreviewPlayback.SAMPLES; i++) {
        float lid = PreviewPlayback.lidAt(i);
        try (var frame = owner.frame(new PreviewPlayback.Sample(i, lid, true), owner.bounds())) {
          data.capacity().require(frame.mesh());
          var nativePose = NativeChestPreview.bake(input.withLid(lid), LIMITS, () -> {});
          assertEquals(
              nativePose.vertices(),
              frame.mesh().vertices().subList(0, nativePose.vertices().size()));
          assertEquals(data.initialMesh().bounds(), frame.mesh().bounds());
          assertSame(pixels, data.scene(frame.mesh()).textures().get(NativeChestPreview.MATERIAL));
        }
        assertEquals(retained, ledger.state().bytes());
      }
      // Continuous pose values use the native easing, rather than blending vertex positions.
      try (var frame =
          owner.frame(new PreviewPlayback.Sample(1, 2, .23f, .123f, false), owner.bounds())) {
        var expected = NativeChestPreview.bake(input.withLid(.123f), LIMITS, () -> {});
        assertEquals(
            expected.vertices(), frame.mesh().vertices().subList(0, expected.vertices().size()));
      }
    }
    assertEquals(0, ledger.state().bytes());
    assertEquals(0, ledger.state().resources());
    assertThrows(
        IllegalStateException.class,
        () -> prepared.owner().frame(StyleChangingChest.manualPose(0), prepared.owner().bounds()));
  }

  @Test
  void canceledEnvelopePreparationLeavesNoCpuOwnerOrFrameCharge() throws Exception {
    var ledger = new GraphicLedger(LIMITS);
    var checks = new int[1];
    assertThrows(
        CancellationException.class,
        () ->
            StyleChangingChest.prepare(
                NativeChestPreviewTest.input(false, false, 0),
                stamp(),
                ledger,
                () -> {
                  if (++checks[0] == 20)
                    throw new CancellationException("canceled during preparation");
                }));
    assertEquals(0, ledger.state().bytes());
    assertEquals(0, ledger.state().resources());
  }
}
