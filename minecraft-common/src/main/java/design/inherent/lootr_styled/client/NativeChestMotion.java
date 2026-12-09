package design.inherent.lootr_styled.client;

import com.mojang.blaze3d.vertex.PoseStack;
import design.inherent.lootr_styled.resources.ChestPreviewInputs;
import design.inherent.lootr_styled.resources.PreviewPlayback;
import design.inherent.reform.presentation.graphics.GraphicGeometryCapacity;
import design.inherent.reform.presentation.graphics.GraphicLimits;
import design.inherent.reform.presentation.graphics.GraphicMesh;
import net.minecraft.client.model.geom.ModelPart;

/** One detached native pose owner. Sampling is explicit preparation work, never ordinary paint. */
final class NativeChestMotion implements AutoCloseable {
  private final ModelPart root;
  private final DetachedEmfChest.Animated rig;
  private final GraphicLimits limits;
  private final Runnable checkpoint;
  private final java.util.List<PartState> initial;
  private boolean closed;

  private record PartState(
      ModelPart part,
      float x,
      float y,
      float z,
      float rx,
      float ry,
      float rz,
      float sx,
      float sy,
      float sz,
      boolean visible,
      boolean skipDraw) {
    PartState(ModelPart part) {
      this(
          part,
          part.x,
          part.y,
          part.z,
          part.xRot,
          part.yRot,
          part.zRot,
          part.xScale,
          part.yScale,
          part.zScale,
          part.visible,
          part.skipDraw);
    }

    void restore() {
      part.x = x;
      part.y = y;
      part.z = z;
      part.xRot = rx;
      part.yRot = ry;
      part.zRot = rz;
      part.xScale = sx;
      part.yScale = sy;
      part.zScale = sz;
      part.visible = visible;
      part.skipDraw = skipDraw;
    }
  }

  NativeChestMotion(ChestPreviewInputs input, GraphicLimits limits, Runnable checkpoint) {
    this.limits = limits;
    this.checkpoint = checkpoint;
    checkpoint.run();
    rig = input.rig().isPresent() ? DetachedEmfChest.animated(input, checkpoint) : null;
    root = rig == null ? NativeChestPreview.nativeRoot() : rig.root;
    var states = new java.util.ArrayList<PartState>();
    for (var part : NativeChestPreview.parts(root)) states.add(new PartState(part));
    initial = java.util.List.copyOf(states);
  }

  /** Known canonical transform/visibility payload, not an estimate of Java object overhead. */
  long poseStateBytes() {
    return initial.size() * (9L * Float.BYTES + 2);
  }

  /**
   * One four-second reference cycle in native 20 Hz units. Reconstruct bounded local expression
   * history so seeking, pausing, and a newly attached branch do not depend on paint/sample count.
   */
  ChestPreviewGeometry phase(PreviewPlayback.Sample phase) {
    if (closed) throw new IllegalStateException("The isolated chest motion is retired");
    if (phase.frame() < 0
        || phase.frame() >= PreviewPlayback.SAMPLES
        || !Float.isFinite(phase.blend())
        || phase.blend() < 0
        || phase.blend() >= 1)
      throw new IllegalArgumentException("The reference animation phase is outside its cycle");
    try {
      for (var state : initial) {
        checkpoint.run();
        state.restore();
      }
      if (rig != null) {
        rig.evaluator.reset();
        for (int i = 0; i < phase.frame(); i++) {
          checkpoint.run();
          rig.sample(PreviewPlayback.lidAt(i), 1 / PreviewPlayback.SAMPLES_PER_SECOND);
        }
      }
      return sample(phase.lid(), phase.blend() / PreviewPlayback.SAMPLES_PER_SECOND);
    } catch (RuntimeException | Error failed) {
      closed = true;
      throw failed;
    }
  }

  ChestPreviewGeometry sample(float lid, double seconds) {
    if (closed) throw new IllegalStateException("The isolated chest motion is retired");
    if (!Float.isFinite(lid)
        || lid < 0
        || lid > 1
        || !Double.isFinite(seconds)
        || seconds < 0
        || seconds > 1)
      throw new IllegalArgumentException(
          "Chest pose and sample duration are outside their admitted domains");
    try {
      checkpoint.run();
      if (rig == null) NativeChestPreview.pose(root, lid);
      else rig.sample(lid, seconds);
      var geometry =
          EntityPreviewGeometry.capture(root, NativeChestPreview.MATERIAL, limits, checkpoint);
      return new ChestPreviewGeometry(
          geometry,
          new ChestPreviewInputs.PoseFacts(lid, rig != null, false),
          EntityPreviewGeometry.hasVisibleGeometry(root.getChild("lid"), checkpoint),
          EntityPreviewGeometry.hasVisibleGeometry(root.getChild("lock"), checkpoint));
    } catch (RuntimeException | Error failed) {
      closed = true;
      throw failed;
    }
  }

  /** Includes hidden cuboids: an admitted expression can reveal them in a later pose. */
  GraphicGeometryCapacity capacity() {
    if (closed) throw new IllegalStateException("The isolated chest motion is retired");
    int[] cubes = {0};
    root.visit(
        new PoseStack(),
        (pose, path, index, cube) -> {
          checkpoint.run();
          cubes[0] = Math.incrementExact(cubes[0]);
        });
    int vertices = Math.multiplyExact(cubes[0], 24);
    int triangles = Math.multiplyExact(cubes[0], 12);
    long bytes = Math.addExact((long) vertices * 36, (long) triangles * 16);
    if (triangles != 0)
      bytes = Math.addExact(bytes, NativeChestPreview.MATERIAL.toString().length() * 2L);
    if (bytes > limits.outputBytes())
      throw new design.inherent.reform.owner.PolicyRefusal(
          "preview.budget", "The complete chest pose exceeds its geometry allowance");
    return new GraphicGeometryCapacity(vertices, triangles, bytes);
  }

  GraphicMesh template() {
    if (closed) throw new IllegalStateException("The isolated chest motion is retired");
    return EntityPreviewGeometry.captureAll(root, NativeChestPreview.MATERIAL, limits, checkpoint);
  }

  public void close() {
    closed = true;
  }
}
