package design.inherent.lootr_styled.client;

import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.graphics.*;
import java.io.*;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Complete frozen native-contribution payload, not a settings/profile or on-disk file format. */
record StyleSceneClip(List<Pane> panes) {
  static final int MAX_BYTES = 20 * 1024 * 1024;
  static final int MAX_TEXT = ((MAX_BYTES + 2) / 3) * 4;
  private static final int MAGIC = 0x4c535031;

  record Pane(String title, List<GraphicScene> frames) {
    Pane {
      if (title.isBlank() || title.length() > 80 || frames.isEmpty() || frames.size() > 80)
        throw new IllegalArgumentException("Invalid preview pane or sample count");
      frames = List.copyOf(frames);
      var first = frames.getFirst();
      for (var frame : frames)
        if (!frame.materials().equals(first.materials())
            || !frame.textures().equals(first.textures()))
          throw new IllegalArgumentException("A pose clip must reuse its frozen texture bindings");
    }
  }

  StyleSceneClip {
    if (panes.isEmpty() || panes.size() > 2)
      throw new IllegalArgumentException("A comparison needs one or two panes");
    panes = sharedFraming(List.copyOf(panes));
    long bytes = 0, pixels = 0;
    int resources = 0;
    for (var pane : panes) {
      for (var frame : pane.frames()) {
        frame.requireBudget(StyleWorkspace.PREVIEW_LIMITS);
        bytes = Math.addExact(bytes, frame.mesh().geometryBytes());
      }
      var first = pane.frames().getFirst();
      resources += first.materials().size() + first.textures().size();
      for (var image : first.textures().values()) {
        bytes = Math.addExact(bytes, image.bytes());
        pixels = Math.addExact(pixels, (long) image.width() * image.height());
      }
    }
    var limits = StyleWorkspace.PREVIEW_LIMITS;
    if (bytes > limits.outputBytes()
        || pixels > limits.decodedPixels()
        || resources > limits.resources()) throw budgetRefusal();
  }

  private static PolicyRefusal budgetRefusal() {
    return new PolicyRefusal(
        "preview.budget",
        "The comparison exceeds its shared preview allowance. Use smaller textures or simpler models.");
  }

  /** Keep one world-space frame across both subjects and every prepared pose. */
  private static List<Pane> sharedFraming(List<Pane> panes) {
    var frames = panes.stream().flatMap(pane -> pane.frames().stream()).toList();
    double minX = Double.POSITIVE_INFINITY, minY = minX, minZ = minX;
    double maxX = Double.NEGATIVE_INFINITY, maxY = maxX, maxZ = maxX;
    for (var frame : frames) {
      if (frame.mesh().isEmpty()) continue;
      var bounds = frame.mesh().bounds();
      minX = Math.min(minX, bounds.minX());
      minY = Math.min(minY, bounds.minY());
      minZ = Math.min(minZ, bounds.minZ());
      maxX = Math.max(maxX, bounds.maxX());
      maxY = Math.max(maxY, bounds.maxY());
      maxZ = Math.max(maxZ, bounds.maxZ());
    }
    if (!Double.isFinite(minX)) return panes;
    var shared = new GraphicMesh.Bounds(minX, minY, minZ, maxX, maxY, maxZ);
    return panes.stream()
        .map(
            pane ->
                new Pane(
                    pane.title(),
                    pane.frames().stream().map(frame -> framed(frame, shared)).toList()))
        .toList();
  }

  private static GraphicScene framed(GraphicScene frame, GraphicMesh.Bounds bounds) {
    var mesh = frame.mesh();
    if (mesh.isEmpty() || mesh.bounds().equals(bounds)) return frame;
    // Public mesh projection includes declared vertices in its bounds. These two anchors have
    // no triangles, so they stabilize fitting without adding rendered faces. Their bytes remain
    // charged with every retained pose, and decoding the clip does not append them again.
    var vertices = new ArrayList<>(mesh.vertices());
    vertices.add(
        new GraphicMesh.Vertex(
            (float) bounds.minX(), (float) bounds.minY(), (float) bounds.minZ(), 0, 0, 0, 0, 1, 0));
    vertices.add(
        new GraphicMesh.Vertex(
            (float) bounds.maxX(), (float) bounds.maxY(), (float) bounds.maxZ(), 0, 0, 0, 0, 1, 0));
    return new GraphicScene(
        new GraphicMesh(StyleWorkspace.PREVIEW_LIMITS, vertices, mesh.triangles()),
        frame.materials(),
        frame.textures());
  }

  String encode() {
    try {
      var bytes = new ByteArrayOutputStream();
      var bounded =
          new OutputStream() {
            public void write(int value) throws IOException {
              if (bytes.size() == MAX_BYTES)
                throw new IOException("Preview clip exceeds output allowance");
              bytes.write(value);
            }

            public void write(byte[] value, int offset, int length) throws IOException {
              if (length > MAX_BYTES - bytes.size())
                throw new IOException("Preview clip exceeds output allowance");
              bytes.write(value, offset, length);
            }
          };
      var out = new DataOutputStream(bounded);
      out.writeInt(MAGIC);
      out.writeInt(panes.size());
      for (var pane : panes) {
        out.writeUTF(pane.title());
        var scene = pane.frames().getFirst();
        var materials =
            scene.materials().entrySet().stream()
                .sorted(
                    Map.Entry.comparingByKey(java.util.Comparator.comparing(DocumentId::toString)))
                .toList();
        var materialIds = materials.stream().map(Map.Entry::getKey).toList();
        out.writeInt(materials.size());
        for (var entry : materials) {
          out.writeUTF(entry.getKey().toString());
          var m = entry.getValue();
          out.writeUTF(m.texture().toString());
          out.writeByte(m.alpha().ordinal());
          out.writeFloat(m.cutoff());
          out.writeByte(m.cull().ordinal());
          out.writeByte(m.filter().ordinal());
          out.writeByte(m.wrap().ordinal());
        }
        out.writeInt(scene.textures().size());
        for (var entry :
            scene.textures().entrySet().stream()
                .sorted(
                    Map.Entry.comparingByKey(java.util.Comparator.comparing(DocumentId::toString)))
                .toList()) {
          var image = entry.getValue();
          out.writeUTF(entry.getKey().toString());
          out.writeInt(image.width());
          out.writeInt(image.height());
          for (int pixel : image.argb()) out.writeInt(pixel);
        }
        out.writeInt(pane.frames().size());
        for (var frame : pane.frames()) {
          var mesh = frame.mesh();
          out.writeInt(mesh.vertices().size());
          for (var vertex : mesh.vertices()) {
            out.writeFloat(vertex.x());
            out.writeFloat(vertex.y());
            out.writeFloat(vertex.z());
            out.writeFloat(vertex.u());
            out.writeFloat(vertex.v());
            out.writeInt(vertex.argb());
            out.writeFloat(vertex.nx());
            out.writeFloat(vertex.ny());
            out.writeFloat(vertex.nz());
          }
          out.writeInt(mesh.triangles().size());
          for (var triangle : mesh.triangles()) {
            out.writeInt(triangle.a());
            out.writeInt(triangle.b());
            out.writeInt(triangle.c());
            out.writeInt(materialIds.indexOf(triangle.material()));
            var lighting = triangle.lighting();
            out.writeByte(lighting.shading().ordinal());
            out.writeByte(lighting.direction().map(Enum::ordinal).orElse(-1));
            out.writeByte(lighting.lightEmission());
            out.writeBoolean(lighting.ambientOcclusion());
          }
        }
      }
      out.flush();
      return Base64.getEncoder().encodeToString(bytes.toByteArray());
    } catch (IOException tooLarge) {
      var refused = budgetRefusal();
      refused.initCause(tooLarge);
      throw refused;
    }
  }

  static StyleSceneClip decode(String payload) {
    if (payload.length() > MAX_TEXT)
      throw new IllegalArgumentException("Preview clip exceeds its text allowance");
    byte[] bytes = Base64.getDecoder().decode(payload);
    if (bytes.length > MAX_BYTES)
      throw new IllegalArgumentException("Preview clip exceeds its byte allowance");
    try {
      var in = new DataInputStream(new ByteArrayInputStream(bytes));
      if (in.readInt() != MAGIC) throw new IOException("Unsupported preview clip");
      int count = count(in, 2, 1);
      var panes = new ArrayList<Pane>();
      long decodedPixels = 0;
      for (int p = 0; p < count; p++) {
        String title = in.readUTF();
        var materials = new LinkedHashMap<DocumentId, GraphicMaterial>();
        int materialCount = count(in, 256, 0);
        for (int i = 0; i < materialCount; i++) {
          var id = id(in);
          var texture = id(in);
          var alpha = enumeration(in, GraphicMaterial.Alpha.values());
          float cutoff = in.readFloat();
          var material =
              new GraphicMaterial(
                  texture,
                  alpha,
                  cutoff,
                  enumeration(in, GraphicMaterial.Cull.values()),
                  enumeration(in, GraphicMaterial.Filter.values()),
                  enumeration(in, GraphicMaterial.Wrap.values()));
          if (materials.putIfAbsent(id, material) != null)
            throw new IOException("Duplicate clip material");
        }
        var textures = new LinkedHashMap<DocumentId, GraphicPixels>();
        int textureCount = count(in, 256, 0);
        for (int i = 0; i < textureCount; i++) {
          var id = id(in);
          int width = in.readInt(), height = in.readInt();
          long area = (long) width * height;
          if (width < 1
              || height < 1
              || area > StyleWorkspace.PREVIEW_LIMITS.decodedPixels() - decodedPixels
              || area > in.available() / 4) throw new IOException("Invalid clip image extent");
          decodedPixels += area;
          int[] pixels = new int[(int) area];
          for (int j = 0; j < pixels.length; j++) pixels[j] = in.readInt();
          if (textures.putIfAbsent(
                  id, new GraphicPixels(StyleWorkspace.PREVIEW_LIMITS, id, width, height, pixels))
              != null) throw new IOException("Duplicate clip texture");
        }
        var materialIds = List.copyOf(materials.keySet());
        int frames = count(in, 80, 1);
        var scenes = new ArrayList<GraphicScene>();
        for (int f = 0; f < frames; f++) {
          int vertices = count(in, in.available() / 36, 0);
          var points = new ArrayList<GraphicMesh.Vertex>();
          for (int i = 0; i < vertices; i++)
            points.add(
                new GraphicMesh.Vertex(
                    in.readFloat(),
                    in.readFloat(),
                    in.readFloat(),
                    in.readFloat(),
                    in.readFloat(),
                    in.readInt(),
                    in.readFloat(),
                    in.readFloat(),
                    in.readFloat()));
          int triangles = count(in, in.available() / 20, 0);
          var faces = new ArrayList<GraphicMesh.Triangle>();
          for (int i = 0; i < triangles; i++) {
            int a = in.readInt(), b = in.readInt(), c = in.readInt(), m = in.readInt();
            if (m < 0 || m >= materialIds.size()) throw new IOException("Unknown clip material");
            var shading = enumeration(in, GraphicLighting.Shading.values());
            int direction = in.readByte();
            if (direction < -1 || direction >= GraphicLighting.Direction.values().length)
              throw new IOException("Invalid lighting direction");
            var lighting =
                new GraphicLighting(
                    shading,
                    direction == -1
                        ? Optional.empty()
                        : Optional.of(GraphicLighting.Direction.values()[direction]),
                    in.readUnsignedByte(),
                    in.readBoolean());
            faces.add(new GraphicMesh.Triangle(a, b, c, materialIds.get(m), lighting));
          }
          scenes.add(
              new GraphicScene(
                  new GraphicMesh(StyleWorkspace.PREVIEW_LIMITS, points, faces),
                  materials,
                  textures));
        }
        panes.add(new Pane(title, scenes));
      }
      if (in.available() != 0) throw new IOException("Trailing preview clip bytes");
      return new StyleSceneClip(panes);
    } catch (IOException invalid) {
      throw new IllegalArgumentException("Invalid prepared preview clip", invalid);
    }
  }

  private static int count(DataInputStream in, int maximum, int minimum) throws IOException {
    int value = in.readInt();
    if (value < minimum || value > maximum)
      throw new IOException("Preview collection exceeds its allowance");
    return value;
  }

  private static DocumentId id(DataInputStream in) throws IOException {
    String value = in.readUTF();
    if (value.length() > 512) throw new IOException("Preview identity is too long");
    return DocumentId.parse(value);
  }

  private static <E> E enumeration(DataInputStream in, E[] values) throws IOException {
    int index = in.readUnsignedByte();
    if (index >= values.length) throw new IOException("Unknown preview policy");
    return values[index];
  }
}
