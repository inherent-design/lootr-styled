package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.graphics.*;
import java.util.ArrayList;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StyleMotionMaterialsTest {
  private static final GraphicLimits LIMITS =
      new GraphicLimits(16L << 20, 32L << 20, 16L << 20, 256, 128L << 20);

  @Test
  void changingNativePosesUseTheCapturedMaterialTableWithoutReadingArtworkAgain() throws Exception {
    var input = NativeChestPreviewTest.input(false, false, 0);
    var ledger = new GraphicLedger(LIMITS);
    var id = NativeChestPreview.MATERIAL;
    var material = StyleStillMaterials.material(id, GraphicMaterial.Alpha.OPAQUE);
    var pixels = new int[64 * 64];
    java.util.Arrays.fill(pixels, -1);
    // Include transparency and partial alpha so this is not just an opaque-ID rename.
    for (int i = 0; i < 64; i++) pixels[i] = 0;
    for (int i = 64; i < 128; i++) pixels[i] = 0x80ffffff;
    var image = new GraphicPixels(LIMITS, id, 64, 64, pixels);
    try (var motion = StyleChestPlayback.prepare(input, ledger, () -> {});
        var template = motion.template()) {
      var scene = new GraphicScene(template.mesh(), Map.of(id, material), Map.of(id, image));
      var classified = StyleStillMaterials.classify(scene, LIMITS, () -> {});
      try (var materials =
          StyleMotionMaterials.prepare(scene, classified, motion.capacity(), ledger, () -> {})) {
        long retained = ledger.state().bytes();
        for (float lid : new float[] {0, .25f, .5f, 1, .5f, 0}) {
          try (var pose = motion.sample(lid, .05);
              var temporary = ledger.reserve(materials.capacity().geometryBytes(), 1)) {
            assertNotNull(temporary);
            var mapped = materials.map(pose.mesh(), () -> {});
            materials.capacity().require(mapped);
            var expected =
                StyleStillMaterials.classify(
                    new GraphicScene(pose.mesh(), Map.of(id, material), Map.of(id, image)),
                    LIMITS,
                    () -> {});
            assertEquals(expected.mesh().triangles(), mapped.triangles());
            assertEquals(expected.mesh().vertices(), mapped.vertices());
          }
          assertEquals(retained, ledger.state().bytes());
        }
        try (var pose = motion.sample(.5f, .05)) {
          var changed = new ArrayList<>(pose.mesh().vertices());
          var vertex = changed.getFirst();
          changed.set(
              0,
              new GraphicMesh.Vertex(
                  vertex.x(),
                  vertex.y(),
                  vertex.z(),
                  123,
                  123,
                  vertex.argb(),
                  vertex.nx(),
                  vertex.ny(),
                  vertex.nz()));
          var unknown = new GraphicMesh(LIMITS, changed, pose.mesh().triangles());
          assertThrows(PolicyRefusal.class, () -> materials.map(unknown, () -> {}));
          assertFalse(materials.map(pose.mesh(), () -> {}).isEmpty());
        }
      }
    }
    assertEquals(0, ledger.state().bytes());
    assertEquals(0, ledger.state().resources());
  }

  @Test
  void hiddenNativeCuboidsAreIncludedInThePreparedTemplate() {
    var root = NativeChestPreview.nativeRoot();
    root.getChild("lid").visible = false;
    root.getChild("lock").visible = false;
    var visible =
        EntityPreviewGeometry.capture(root, NativeChestPreview.MATERIAL, LIMITS, () -> {});
    var all = EntityPreviewGeometry.captureAll(root, NativeChestPreview.MATERIAL, LIMITS, () -> {});
    assertTrue(all.vertices().size() > visible.vertices().size());
    root.getChild("lid").visible = true;
    root.getChild("lock").visible = true;
    assertEquals(
        EntityPreviewGeometry.capture(root, NativeChestPreview.MATERIAL, LIMITS, () -> {})
            .vertices(),
        all.vertices());
  }
}
