package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.graphics.*;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class StyleSceneClipTest {
  private static GraphicScene scene() {
    var texture = DocumentId.parse("test:paint");
    var material = DocumentId.parse("test:surface");
    var limits = StyleWorkspace.PREVIEW_LIMITS;
    var mesh =
        new GraphicMesh(
            limits,
            List.of(
                new GraphicMesh.Vertex(0, 0, 0, 0, 0, -1, 0, 0, 1),
                new GraphicMesh.Vertex(1, 0, 0, 1, 0, -1, 0, 0, 1),
                new GraphicMesh.Vertex(0, 1, 0, 0, 1, -1, 0, 0, 1)),
            List.of(new GraphicMesh.Triangle(0, 1, 2, material)));
    return new GraphicScene(
        mesh,
        Map.of(
            material,
            new GraphicMaterial(
                texture,
                GraphicMaterial.Alpha.CUTOUT,
                .1f,
                GraphicMaterial.Cull.BACK,
                GraphicMaterial.Filter.NEAREST,
                GraphicMaterial.Wrap.REPEAT)),
        Map.of(
            texture, new GraphicPixels(limits, texture, 2, 1, new int[] {0xffab1234, 0x40102030})));
  }

  @Test
  void completeComparisonRoundTripsGeometryMaterialPixelsAndSharedFrameBindings() {
    var scene = scene();
    var clip =
        new StyleSceneClip(
            List.of(
                new StyleSceneClip.Pane("A: Current appearance", List.of(scene, scene)),
                new StyleSceneClip.Pane("B: Selected appearance", List.of(scene))));
    var encoded = clip.encode();
    var decoded = StyleSceneClip.decode(encoded);
    assertEquals(encoded, decoded.encode());
    assertEquals(2, decoded.panes().size());
    assertEquals("A: Current appearance", decoded.panes().getFirst().title());
    for (var pane : decoded.panes())
      for (var frame : pane.frames()) assertTrue(StyleSceneComparison.equivalent(scene, frame));
    assertSame(
        decoded.panes().getFirst().frames().getFirst().textures().values().iterator().next(),
        decoded.panes().getFirst().frames().get(1).textures().values().iterator().next());
  }

  @Test
  void corruptAndTruncatedPayloadsAndClaimedHugeImagesAreRefusedBeforeAllocation()
      throws Exception {
    var payload =
        new StyleSceneClip(List.of(new StyleSceneClip.Pane("Current", List.of(scene())))).encode();
    var bytes = Base64.getDecoder().decode(payload);
    for (var invalid :
        List.of(
            "not-base64!",
            "",
            Base64.getEncoder().encodeToString(Arrays.copyOf(bytes, bytes.length - 1)),
            Base64.getEncoder().encodeToString(Arrays.copyOf(bytes, bytes.length + 1))))
      assertThrows(IllegalArgumentException.class, () -> StyleSceneClip.decode(invalid));
    var huge = new ByteArrayOutputStream();
    var out = new DataOutputStream(huge);
    out.writeInt(0x4c535031);
    out.writeInt(1);
    out.writeUTF("Current");
    out.writeInt(0);
    out.writeInt(1);
    out.writeUTF("test:huge");
    out.writeInt(Integer.MAX_VALUE);
    out.writeInt(Integer.MAX_VALUE);
    out.flush();
    assertThrows(
        IllegalArgumentException.class,
        () -> StyleSceneClip.decode(Base64.getEncoder().encodeToString(huge.toByteArray())));
  }

  @Test
  void twoIndividuallyAdmittedPanesShareOneResourceAllowance() {
    var original = scene();
    var materials = new LinkedHashMap<>(original.materials());
    for (int i = 1; i < 130; i++)
      materials.put(
          DocumentId.parse("test:surface_" + i), original.materials().values().iterator().next());
    var mesh =
        new GraphicMesh(
            StyleWorkspace.PREVIEW_LIMITS,
            original.mesh().vertices(),
            materials.keySet().stream().map(id -> new GraphicMesh.Triangle(0, 1, 2, id)).toList());
    var manyMaterials = new GraphicScene(mesh, materials, original.textures());
    var pane = new StyleSceneClip.Pane("Current", List.of(manyMaterials));
    assertDoesNotThrow(() -> new StyleSceneClip(List.of(pane)));
    budgetRefused(() -> new StyleSceneClip(List.of(pane, pane)));
  }

  @Test
  void retainedPoseGeometryCountsAcrossTheWholeClipEvenWhenObjectsAreShared() {
    var original = scene();
    var mesh =
        new GraphicMesh(
            StyleWorkspace.PREVIEW_LIMITS,
            Collections.nCopies(16000, original.mesh().vertices().getFirst()),
            original.mesh().triangles());
    var frame = new GraphicScene(mesh, original.materials(), original.textures());
    assertDoesNotThrow(
        () -> new StyleSceneClip(List.of(new StyleSceneClip.Pane("Current", List.of(frame)))));
    var motion = new StyleSceneClip.Pane("Current", Collections.nCopies(80, frame));
    budgetRefused(() -> new StyleSceneClip(List.of(motion)));
  }

  @Test
  void decodedTexturesAndEncodedOutputHaveSeparateBounds() {
    var original = scene();
    var id = original.textures().keySet().iterator().next();
    var pixels = new GraphicPixels(StyleWorkspace.PREVIEW_LIMITS, id, 3000, 2000, new int[6000000]);
    var frame = new GraphicScene(original.mesh(), original.materials(), Map.of(id, pixels));
    var pane = new StyleSceneClip.Pane("Current", List.of(frame));
    var single = new StyleSceneClip(List.of(pane));
    assertInstanceOf(java.io.IOException.class, budgetRefused(single::encode).getCause());
    budgetRefused(() -> new StyleSceneClip(List.of(pane, pane)));
  }

  @Test
  void comparisonAndMotionKeepTheUnmovingBaseInOneSharedFrame() {
    var closed = scene();
    var vertices = new ArrayList<>(closed.mesh().vertices());
    var lid = vertices.get(2);
    vertices.set(
        2,
        new GraphicMesh.Vertex(
            lid.x(), 2, lid.z(), lid.u(), lid.v(), lid.argb(), lid.nx(), lid.ny(), lid.nz()));
    var open =
        new GraphicScene(
            new GraphicMesh(StyleWorkspace.PREVIEW_LIMITS, vertices, closed.mesh().triangles()),
            closed.materials(),
            closed.textures());
    var clip =
        new StyleSceneClip(
            List.of(
                new StyleSceneClip.Pane("A", List.of(closed)),
                new StyleSceneClip.Pane("B", List.of(closed, open))));
    byte[] encoded = null;
    for (var pane : clip.panes()) {
      for (var frame : pane.frames()) {
        var projection =
            GraphicProjection.project(
                frame, GraphicCamera.STANDARD, 1, StyleWorkspace.PREVIEW_LIMITS);
        var base = new byte[12];
        projection.vertices().get(base);
        if (encoded == null) encoded = base;
        else
          assertArrayEquals(
              encoded, base, "An unmoved base must not move as the lid or pane changes");
        assertEquals(
            3 * GraphicProjection.VERTEX_BYTES,
            projection.vertices().remaining(),
            "Bounds-only vertices must not be submitted as geometry");
        assertEquals(closed.mesh().triangles(), frame.mesh().triangles());
        assertEquals(open.mesh().bounds(), frame.mesh().bounds());
      }
    }
    var padded = clip.panes().getFirst().frames().getFirst();
    assertEquals(closed.mesh().geometryBytes() + 2 * 36, padded.mesh().geometryBytes());
    assertSame(
        closed.textures().values().iterator().next(), padded.textures().values().iterator().next());
    var payload = clip.encode();
    assertEquals(
        payload,
        StyleSceneClip.decode(payload).encode(),
        "Decoding must not grow the framing anchors");
  }

  @Test
  void alreadySharedAndEmptyBoundsNeedNoPadding() {
    var original = scene();
    var empty =
        new GraphicScene(
            new GraphicMesh(StyleWorkspace.PREVIEW_LIMITS, List.of(), List.of()),
            Map.of(),
            Map.of());
    var clip =
        new StyleSceneClip(
            List.of(
                new StyleSceneClip.Pane("A", List.of(original, original)),
                new StyleSceneClip.Pane("B", List.of(empty))));
    assertSame(original, clip.panes().getFirst().frames().getFirst());
    assertSame(empty, clip.panes().get(1).frames().getFirst());
  }

  @Test
  void framingAnchorsCannotExceedTheAggregateGeometryAllowance() {
    var original = scene();
    int count = (int) (StyleWorkspace.PREVIEW_LIMITS.outputBytes() / (80 * 36));
    GraphicScene closed;
    long unframed;
    do {
      var vertices = new ArrayList<>(original.mesh().vertices());
      vertices.addAll(Collections.nCopies(count-- - vertices.size(), vertices.getFirst()));
      closed =
          new GraphicScene(
              new GraphicMesh(StyleWorkspace.PREVIEW_LIMITS, vertices, original.mesh().triangles()),
              original.materials(),
              original.textures());
      unframed =
          80 * closed.mesh().geometryBytes()
              + original.textures().values().iterator().next().bytes();
    } while (unframed > StyleWorkspace.PREVIEW_LIMITS.outputBytes());
    assertTrue(unframed + 79 * 2 * 36 > StyleWorkspace.PREVIEW_LIMITS.outputBytes());
    var raised = new ArrayList<>(closed.mesh().vertices());
    var point = raised.get(2);
    raised.set(
        2,
        new GraphicMesh.Vertex(
            point.x(),
            2,
            point.z(),
            point.u(),
            point.v(),
            point.argb(),
            point.nx(),
            point.ny(),
            point.nz()));
    var open =
        new GraphicScene(
            new GraphicMesh(StyleWorkspace.PREVIEW_LIMITS, raised, closed.mesh().triangles()),
            closed.materials(),
            closed.textures());
    var frames = new ArrayList<>(Collections.nCopies(79, closed));
    frames.add(open);
    var pane = new StyleSceneClip.Pane("Motion", frames);
    budgetRefused(() -> new StyleSceneClip(List.of(pane)));
  }

  private static PolicyRefusal budgetRefused(org.junit.jupiter.api.function.Executable action) {
    var refused = assertThrows(PolicyRefusal.class, action);
    assertFalse(refused.report().valid());
    assertEquals("preview.budget", refused.report().issues().getFirst().code());
    assertTrue(refused.getMessage().contains("smaller textures or simpler models"));
    return refused;
  }
}
