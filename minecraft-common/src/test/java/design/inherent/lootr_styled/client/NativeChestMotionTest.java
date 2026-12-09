package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.resources.PreviewPlayback;
import design.inherent.reform.presentation.graphics.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class NativeChestMotionTest {
  private static final GraphicLimits LIMITS =
      new GraphicLimits(16L << 20, 32L << 20, 16L << 20, 256, 128L << 20);

  @Test
  void samplesUseActualVersionFactoriesAndDoNotRetainOldGeometryOrWorldState() throws Exception {
    var input = NativeChestPreviewTest.input(false, false, 0);
    var motion = new NativeChestMotion(input, LIMITS, () -> {});
    try (motion) {
      var first = motion.sample(0, 0);
      var middle = motion.sample(.5f, .05);
      var last = motion.sample(0, .05);
      assertEquals(first.mesh().vertices(), last.mesh().vertices());
      assertNotEquals(first.mesh().vertices(), middle.mesh().vertices());
      assertEquals(
          NativeChestPreview.bake(input.withLid(.5f), LIMITS, () -> {}).vertices(),
          middle.mesh().vertices());
      assertFalse(middle.pose().evaluatesRigAnimations());
      assertFalse(middle.pose().usesWorldState());
      assertTrue(middle.nativeControlHasGeometry());
    }
    assertThrows(IllegalStateException.class, () -> motion.sample(0, .05));
  }

  @Test
  void cancellationPoisonsOnlyTheOwnedSessionAndCannotResumePartiallyMutatedState()
      throws Exception {
    var cancelled = new AtomicBoolean();
    var input = NativeChestPreviewTest.input(false, false, 0);
    var motion =
        new NativeChestMotion(
            input,
            LIMITS,
            () -> {
              if (cancelled.get()) throw new CancellationException();
            });
    motion.sample(0, 0);
    cancelled.set(true);
    assertThrows(CancellationException.class, () -> motion.sample(.5f, .05));
    cancelled.set(false);
    assertThrows(IllegalStateException.class, () -> motion.sample(0, .05));
    try (var fresh = new NativeChestMotion(input, LIMITS, () -> {})) {
      assertFalse(fresh.sample(0, 0).mesh().isEmpty());
      assertThrows(IllegalArgumentException.class, () -> fresh.sample(2, .05));
      assertFalse(fresh.sample(0, 0).mesh().isEmpty());
    }
  }

  @Test
  void fullNativeCycleUsesOneClockAndSharedFrozenBindingsAcrossBothPanes() throws Exception {
    var input = NativeChestPreviewTest.input(false, false, 0);
    var material = NativeChestPreview.MATERIAL;
    var materials =
        Map.of(
            material,
            new GraphicMaterial(
                material,
                GraphicMaterial.Alpha.OPAQUE,
                0,
                GraphicMaterial.Cull.NONE,
                GraphicMaterial.Filter.NEAREST,
                GraphicMaterial.Wrap.CLAMP));
    // A one-pixel test texture exercises geometry/codec ownership, not actual artwork rendering.
    var pixels = new GraphicPixels(LIMITS, material, 1, 1, new int[] {-1});
    var textures = Map.of(material, pixels);
    var first = new ArrayList<GraphicScene>();
    var second = new ArrayList<GraphicScene>();
    var clock = new PreviewPlayback();
    long start = 1_000_000_000L;
    assertFalse(clock.sample(start).playing());
    clock.play(start);
    try (var a = new NativeChestMotion(input, LIMITS, () -> {});
        var b = new NativeChestMotion(input, LIMITS, () -> {})) {
      for (int i = 0; i < PreviewPlayback.SAMPLES; i++) {
        var sample = clock.sample(start + i * 50_000_000L);
        assertEquals(i, sample.frame());
        assertEquals(0, sample.blend());
        double duration = i == 0 ? 0 : .05;
        var mesh = a.sample(sample.lid(), duration).mesh();
        var other = b.sample(sample.lid(), duration).mesh();
        assertEquals(mesh.vertices(), other.vertices());
        assertEquals(
            NativeChestPreview.bake(input.withLid(sample.lid()), LIMITS, () -> {}).vertices(),
            mesh.vertices());
        first.add(new GraphicScene(mesh, materials, textures));
        second.add(new GraphicScene(other, materials, textures));
      }
      assertEquals(
          first.getFirst().mesh().vertices(),
          a.sample(clock.sample(start + 4_000_000_000L).lid(), .05).mesh().vertices());
    }
    clock.retire();
    assertThrows(IllegalStateException.class, () -> clock.sample(start));
    assertNotEquals(first.getFirst().mesh().vertices(), first.get(20).mesh().vertices());
    var clip =
        new StyleSceneClip(
            List.of(new StyleSceneClip.Pane("A", first), new StyleSceneClip.Pane("B", second)));
    byte[] fixed = null;
    int unmoved = -1;
    for (int i = 0; i < first.getFirst().mesh().vertices().size(); i++) {
      if (first
          .getFirst()
          .mesh()
          .vertices()
          .get(i)
          .equals(first.get(20).mesh().vertices().get(i))) {
        unmoved = i;
        break;
      }
    }
    assertTrue(unmoved >= 0, "The native chest must retain an unmoving body vertex");
    for (var pane : clip.panes()) {
      for (var frame : pane.frames()) {
        assertSame(pixels, frame.textures().get(material));
        var projected =
            GraphicProjection.project(frame, GraphicCamera.STANDARD, 1, LIMITS).vertices();
        int submitted = submittedIndex(frame.mesh(), unmoved);
        projected.position(submitted * GraphicProjection.VERTEX_BYTES);
        var position = new byte[12];
        projected.get(position);
        if (fixed == null) fixed = position;
        else
          assertArrayEquals(
              fixed, position, "Native motion or another pane changed the body's projection");
      }
    }
    var encoded = clip.encode();
    var decoded = StyleSceneClip.decode(encoded);
    assertEquals(encoded, decoded.encode());
    assertEquals(PreviewPlayback.SAMPLES, decoded.panes().getFirst().frames().size());
    var frames = decoded.panes().getFirst().frames();
    assertSame(
        frames.getFirst().textures().get(material), frames.getLast().textures().get(material));
  }

  private static int submittedIndex(GraphicMesh mesh, int vertex) {
    for (int i = 0; i < mesh.triangles().size(); i++) {
      var triangle = mesh.triangles().get(i);
      if (triangle.a() == vertex) return i * 3;
      if (triangle.b() == vertex) return i * 3 + 1;
      if (triangle.c() == vertex) return i * 3 + 2;
    }
    throw new AssertionError("The body vertex has no rendered face");
  }
}
