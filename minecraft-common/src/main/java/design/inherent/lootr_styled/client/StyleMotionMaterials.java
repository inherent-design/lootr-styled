package design.inherent.lootr_styled.client;

import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.graphics.GraphicGeometryCapacity;
import design.inherent.reform.presentation.graphics.GraphicLedger;
import design.inherent.reform.presentation.graphics.GraphicLimits;
import design.inherent.reform.presentation.graphics.GraphicMesh;
import design.inherent.reform.presentation.graphics.GraphicScene;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Frozen cuboid UV classifications; frame evaluation neither decodes nor scans artwork. */
final class StyleMotionMaterials implements AutoCloseable {
  private record Surface(DocumentId material, float u0, float v0, float u1, float v1) {
    static Surface of(GraphicMesh mesh, GraphicMesh.Triangle triangle) {
      var a = mesh.vertices().get(triangle.a());
      var b = mesh.vertices().get(triangle.b());
      var c = mesh.vertices().get(triangle.c());
      return new Surface(
          triangle.material(),
          Math.min(a.u(), Math.min(b.u(), c.u())),
          Math.min(a.v(), Math.min(b.v(), c.v())),
          Math.max(a.u(), Math.max(b.u(), c.u())),
          Math.max(a.v(), Math.max(b.v(), c.v())));
    }
  }

  private final GraphicLimits limits;
  private final GraphicGeometryCapacity capacity;
  private GraphicLedger.Allocation allocation;
  private Map<Surface, DocumentId> classified;

  private StyleMotionMaterials(
      GraphicLimits limits,
      GraphicGeometryCapacity capacity,
      GraphicLedger.Allocation allocation,
      Map<Surface, DocumentId> classified) {
    this.limits = limits;
    this.capacity = capacity;
    this.allocation = allocation;
    this.classified = classified;
  }

  static StyleMotionMaterials prepare(
      GraphicScene template,
      GraphicScene classifiedTemplate,
      GraphicGeometryCapacity rawCapacity,
      GraphicLedger ledger,
      Runnable checkpoint) {
    var input = template.mesh();
    var output = classifiedTemplate.mesh();
    if (!input.vertices().equals(output.vertices())
        || input.triangles().size() != output.triangles().size())
      throw new IllegalArgumentException("Material classification changed the native geometry");
    long bytes = 0;
    for (int i = 0; i < input.triangles().size(); i++) {
      checkpoint.run();
      bytes =
          Math.addExact(
              bytes,
              16L
                  + input.triangles().get(i).material().toString().length() * 2L
                  + output.triangles().get(i).material().toString().length() * 2L);
    }
    // Count every source triangle conservatively before copying the immutable lookup table.
    var allocation = ledger.reserve(bytes, 1);
    try {
      var mappings = new HashMap<Surface, DocumentId>();
      for (int i = 0; i < input.triangles().size(); i++) {
        checkpoint.run();
        var before = input.triangles().get(i);
        var after = output.triangles().get(i);
        if (before.a() != after.a()
            || before.b() != after.b()
            || before.c() != after.c()
            || !before.lighting().equals(after.lighting()))
          throw new IllegalArgumentException("Material classification changed a native face");
        var previous = mappings.putIfAbsent(Surface.of(input, before), after.material());
        if (previous != null && !previous.equals(after.material()))
          throw new IllegalArgumentException("One captured UV region has conflicting materials");
      }
      long materialBytes = 0;
      for (var id : classifiedTemplate.materials().keySet())
        materialBytes = Math.addExact(materialBytes, id.toString().length() * 2L);
      long geometryBytes =
          Math.addExact(
              (long) rawCapacity.vertices() * 36 + (long) rawCapacity.triangles() * 16,
              materialBytes);
      // Two real, nonrendered envelope vertices keep the caller's declared framing stable.
      var capacity =
          new GraphicGeometryCapacity(
              Math.addExact(rawCapacity.vertices(), 2),
              rawCapacity.triangles(),
              Math.addExact(geometryBytes, 72));
      if (capacity.geometryBytes() > ledger.limits().outputBytes())
        throw new PolicyRefusal("preview.budget", "The classified pose exceeds its allowance");
      checkpoint.run();
      return new StyleMotionMaterials(ledger.limits(), capacity, allocation, Map.copyOf(mappings));
    } catch (RuntimeException | Error failed) {
      allocation.close();
      throw failed;
    }
  }

  GraphicGeometryCapacity capacity() {
    requireOpen();
    return capacity;
  }

  /** The caller reserves this capacity before constructing a replacement pose. */
  GraphicMesh map(GraphicMesh pose, Runnable checkpoint) {
    requireOpen();
    var triangles = new ArrayList<GraphicMesh.Triangle>(pose.triangles().size());
    for (var triangle : pose.triangles()) {
      checkpoint.run();
      var id = classified.get(Surface.of(pose, triangle));
      if (id == null)
        throw new PolicyRefusal(
            "lootr_styled.preview.frame_uv_changed",
            "The animated pose uses an uncaptured artwork region. Prepare the preview again.");
      triangles.add(
          new GraphicMesh.Triangle(
              triangle.a(), triangle.b(), triangle.c(), id, triangle.lighting()));
    }
    var result = new GraphicMesh(limits, pose.vertices(), triangles);
    capacity.require(result);
    return result;
  }

  private void requireOpen() {
    if (classified == null) throw new IllegalStateException("The motion materials have retired");
  }

  @Override
  public void close() {
    if (classified == null) return;
    classified = null;
    allocation.close();
    allocation = null;
  }
}
