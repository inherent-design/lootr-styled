package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.presentation.graphics.*;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class StyleSceneComparisonTest {
  private static GraphicScene scene(
      String namespace, int pixel, float offset, GraphicMaterial.Filter filter) {
    var texture = DocumentId.parse(namespace + ":texture");
    var material = DocumentId.parse(namespace + ":material");
    var limits = StyleWorkspace.PREVIEW_LIMITS;
    var vertices =
        List.of(
            new GraphicMesh.Vertex(offset, 0, 0, 0, 0, -1, 0, 0, 1),
            new GraphicMesh.Vertex(offset + 1, 0, 0, 1, 0, -1, 0, 0, 1),
            new GraphicMesh.Vertex(offset, 1, 0, 0, 1, -1, 0, 0, 1));
    var mesh =
        new GraphicMesh(limits, vertices, List.of(new GraphicMesh.Triangle(0, 1, 2, material)));
    return new GraphicScene(
        mesh,
        Map.of(
            material,
            new GraphicMaterial(
                texture,
                GraphicMaterial.Alpha.OPAQUE,
                0,
                GraphicMaterial.Cull.BACK,
                filter,
                GraphicMaterial.Wrap.CLAMP)),
        Map.of(texture, new GraphicPixels(limits, texture, 1, 1, new int[] {pixel})));
  }

  @Test
  void cachedIdentityTracksPixelsGeometryAndSamplingRatherThanNames() {
    var baseline =
        StyleSceneComparison.fingerprint(
            scene("first", 0xffab1234, 0, GraphicMaterial.Filter.NEAREST), () -> {});
    assertEquals(
        baseline,
        StyleSceneComparison.fingerprint(
            scene("other", 0xffab1234, 0, GraphicMaterial.Filter.NEAREST), () -> {}));
    assertNotEquals(
        baseline,
        StyleSceneComparison.fingerprint(
            scene("first", 0xffab1235, 0, GraphicMaterial.Filter.NEAREST), () -> {}));
    assertNotEquals(
        baseline,
        StyleSceneComparison.fingerprint(
            scene("first", 0xffab1234, 1, GraphicMaterial.Filter.NEAREST), () -> {}));
    assertNotEquals(
        baseline,
        StyleSceneComparison.fingerprint(
            scene("first", 0xffab1234, 0, GraphicMaterial.Filter.LINEAR), () -> {}));
    assertThrows(
        IllegalStateException.class,
        () ->
            StyleSceneComparison.fingerprint(
                scene("first", 0xffab1234, 0, GraphicMaterial.Filter.NEAREST),
                () -> {
                  throw new IllegalStateException("cancelled");
                }));
  }

  @Test
  void identicalPreparedInputsCanHideBDespiteDifferentNamesButSameIdsCannotHideChangedPixels() {
    var a = scene("first", 0xffab1234, 0, GraphicMaterial.Filter.NEAREST);
    assertTrue(
        StyleSceneComparison.equivalent(
            a, scene("other", 0xffab1234, 0, GraphicMaterial.Filter.NEAREST)));
    assertFalse(
        StyleSceneComparison.equivalent(
            a, scene("first", 0xffab1235, 0, GraphicMaterial.Filter.NEAREST)));
    assertFalse(
        StyleSceneComparison.equivalent(
            a, scene("first", 0xffab1234, 1, GraphicMaterial.Filter.NEAREST)));
    assertFalse(
        StyleSceneComparison.equivalent(
            a, scene("first", 0xffab1234, 0, GraphicMaterial.Filter.LINEAR)));
  }
}
