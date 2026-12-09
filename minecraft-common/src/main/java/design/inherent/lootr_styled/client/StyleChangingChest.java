package design.inherent.lootr_styled.client;

import design.inherent.lootr_styled.resources.ChestPreviewInputs;
import design.inherent.lootr_styled.resources.PreviewPlayback;
import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.graphics.*;
import java.util.ArrayList;
import java.util.List;

/** One frozen resource preparation and a bounded, explicitly sampled detached chest evaluator. */
final class StyleChangingChest implements AutoCloseable {
  record Prepared(StyleChangingChest owner, GraphicMotionData data) {}

  final class Frame implements AutoCloseable {
    private GraphicMesh mesh;
    private GraphicLedger.Allocation allocation;

    private Frame(GraphicMesh mesh, GraphicLedger.Allocation allocation) {
      this.mesh = mesh;
      this.allocation = allocation;
    }

    GraphicMesh mesh() {
      if (mesh == null) throw new IllegalStateException("The sampled frame has retired");
      return mesh;
    }

    public void close() {
      if (allocation == null) return;
      mesh = null;
      allocation.close();
      allocation = null;
    }
  }

  private final GraphicLedger ledger;
  private final GraphicSourceStamp stamp;
  private final GraphicMesh.Bounds bounds;
  private StyleChestPlayback playback;
  private StyleMotionMaterials materials;

  private StyleChangingChest(
      GraphicLedger ledger,
      GraphicSourceStamp stamp,
      GraphicMesh.Bounds bounds,
      StyleChestPlayback playback,
      StyleMotionMaterials materials) {
    this.ledger = ledger;
    this.stamp = stamp;
    this.bounds = bounds;
    this.playback = playback;
    this.materials = materials;
  }

  static Prepared prepare(
      ChestPreviewInputs input, GraphicSourceStamp stamp, GraphicLedger ledger, Runnable checkpoint)
      throws Exception {
    // This finite preparation pass retains only a six-number envelope, not 80 poses or textures.
    // It uses another charged evaluator so sampling cannot advance the live evaluator's vars.
    GraphicMesh.Bounds envelope = null;
    try (var reference = StyleChestPlayback.prepare(input, ledger, checkpoint)) {
      for (int i = 0; i < PreviewPlayback.SAMPLES; i++) {
        checkpoint.run();
        try (var sample =
            reference.phase(new PreviewPlayback.Sample(i, PreviewPlayback.lidAt(i), false))) {
          if (!sample.mesh().isEmpty()) envelope = union(envelope, sample.mesh().bounds());
        }
      }
    }
    var playback = StyleChestPlayback.prepare(input, ledger, checkpoint);
    StyleMotionMaterials materials = null;
    StyleChangingChest owner = null;
    try (var template = playback.template()) {
      var mesh =
          StylePreviewMesh.chest(
              input,
              template.mesh(),
              ledger.limits(),
              texture -> StyleStillMaterials.material(texture, GraphicMaterial.Alpha.OPAQUE),
              checkpoint);
      var captured = mesh.prepare(ledger, StyleGraphicProvider.METADATA, checkpoint);
      var classified = StyleStillMaterials.classify(captured, ledger.limits(), checkpoint);
      materials =
          StyleMotionMaterials.prepare(
              captured, classified, playback.capacity(), ledger, checkpoint);
      // Include the requested manual pose; initial motion is never started by preparation.
      try (var initial = playback.phase(manualPose(input.subject().lid()))) {
        if (!initial.mesh().isEmpty()) envelope = union(envelope, initial.mesh().bounds());
      }
      if (envelope == null) envelope = new GraphicMesh.Bounds(0, 0, 0, 0, 0, 0);
      envelope = margin(envelope);
      // Start the live expression session at the requested pose, not after the envelope pass.
      playback.close();
      playback = StyleChestPlayback.prepare(input, ledger, checkpoint);
      owner = new StyleChangingChest(ledger, stamp, envelope, playback, materials);
      try (var initial = owner.frame(manualPose(input.subject().lid()), envelope)) {
        var facts =
            List.of(
                new GraphicSceneData.Fact(
                    DocumentId.parse("lootr_styled:preview/native_motion"),
                    "Native lid input",
                    "Game-version lid and lock transforms; rig geometry is evaluated separately"),
                new GraphicSceneData.Fact(
                    DocumentId.parse("lootr_styled:preview/rig_motion"),
                    "Rig animation",
                    input.rig().isPresent()
                        ? "Isolated supported expressions; no world or entity state"
                        : "No rig selected"),
                new GraphicSceneData.Fact(
                    DocumentId.parse("lootr_styled:preview/texture_motion"),
                    "Texture animation",
                    "Static first frame; texture-frame playback is not provided"));
        var data =
            new GraphicMotionData(
                stamp,
                initial.mesh(),
                classified.materials(),
                classified.textures(),
                materials.capacity(),
                GraphicCamera.STANDARD,
                facts);
        data.requireBudget(ledger.limits());
        checkpoint.run();
        return new Prepared(owner, data);
      }
    } catch (Exception | Error failed) {
      if (owner != null) owner.close();
      else {
        playback.close();
        if (materials != null) materials.close();
      }
      throw failed;
    }
  }

  GraphicSourceStamp stamp() {
    return stamp;
  }

  GraphicMesh.Bounds bounds() {
    return bounds;
  }

  Frame frame(PreviewPlayback.Sample phase, GraphicMesh.Bounds sharedBounds) {
    if (playback == null) throw new IllegalStateException("The animated chest has retired");
    var allocation = ledger.reserve(materials.capacity().geometryBytes(), 1);
    try (var raw = playback.phase(phase)) {
      var mapped = materials.map(raw.mesh(), () -> {});
      if (!mapped.isEmpty() && !contains(bounds, mapped.bounds()))
        throw new PolicyRefusal(
            "lootr_styled.preview.animation_bounds",
            "The rig moved outside its prepared preview envelope. Pause and inspect its animation inputs.");
      var vertices = new ArrayList<>(mapped.vertices());
      vertices.add(anchor(sharedBounds.minX(), sharedBounds.minY(), sharedBounds.minZ()));
      vertices.add(anchor(sharedBounds.maxX(), sharedBounds.maxY(), sharedBounds.maxZ()));
      var framed = new GraphicMesh(ledger.limits(), vertices, mapped.triangles());
      materials.capacity().require(framed);
      return new Frame(framed, allocation);
    } catch (RuntimeException | Error failed) {
      allocation.close();
      throw failed;
    }
  }

  private static GraphicMesh.Vertex anchor(double x, double y, double z) {
    return new GraphicMesh.Vertex((float) x, (float) y, (float) z, 0, 0, 0, 0, 1, 0);
  }

  static PreviewPlayback.Sample manualPose(float lid) {
    var clock = new PreviewPlayback();
    clock.lid(lid);
    return clock.sample(0);
  }

  static GraphicMesh.Bounds union(GraphicMesh.Bounds a, GraphicMesh.Bounds b) {
    if (a == null) return b;
    return new GraphicMesh.Bounds(
        Math.min(a.minX(), b.minX()),
        Math.min(a.minY(), b.minY()),
        Math.min(a.minZ(), b.minZ()),
        Math.max(a.maxX(), b.maxX()),
        Math.max(a.maxY(), b.maxY()),
        Math.max(a.maxZ(), b.maxZ()));
  }

  private static GraphicMesh.Bounds margin(GraphicMesh.Bounds value) {
    double margin =
        Math.max(
            1.0 / 16,
            Math.max(
                    value.maxX() - value.minX(),
                    Math.max(value.maxY() - value.minY(), value.maxZ() - value.minZ()))
                * .1);
    return new GraphicMesh.Bounds(
        value.minX() - margin,
        value.minY() - margin,
        value.minZ() - margin,
        value.maxX() + margin,
        value.maxY() + margin,
        value.maxZ() + margin);
  }

  private static boolean contains(GraphicMesh.Bounds outer, GraphicMesh.Bounds inner) {
    return inner.minX() >= outer.minX()
        && inner.minY() >= outer.minY()
        && inner.minZ() >= outer.minZ()
        && inner.maxX() <= outer.maxX()
        && inner.maxY() <= outer.maxY()
        && inner.maxZ() <= outer.maxZ();
  }

  public void close() {
    if (playback == null) return;
    playback.close();
    playback = null;
    materials.close();
    materials = null;
  }
}
