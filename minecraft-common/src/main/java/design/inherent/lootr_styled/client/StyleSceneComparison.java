package design.inherent.lootr_styled.client;

import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.presentation.graphics.GraphicMaterial;
import design.inherent.reform.presentation.graphics.GraphicPixels;
import design.inherent.reform.presentation.graphics.GraphicScene;
import design.inherent.reform.presentation.graphics.GraphicSceneData;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/** Positive equivalence of prepared draw inputs, independent of titles and source resource IDs. */
final class StyleSceneComparison {
  static final DocumentId IDENTITY = DocumentId.parse("lootr_styled:preview/effective_draw_inputs");

  private StyleSceneComparison() {}

  static GraphicSceneData.Fact identity(GraphicScene scene, Runnable checkpoint) {
    return new GraphicSceneData.Fact(
        IDENTITY, "Prepared appearance identity", fingerprint(scene, checkpoint));
  }

  /** Hash actual draw values, not resource names. Pixel data is visited once per used texture. */
  static String fingerprint(GraphicScene scene, Runnable checkpoint) {
    var digest = digest();
    var pixels = new HashMap<DocumentId, byte[]>();
    var materials = new HashMap<DocumentId, byte[]>();
    try (var out =
        new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), digest))) {
      out.writeInt(scene.mesh().vertices().size());
      for (var v : scene.mesh().vertices()) {
        checkpoint.run();
        out.writeFloat(v.x());
        out.writeFloat(v.y());
        out.writeFloat(v.z());
        out.writeFloat(v.u());
        out.writeFloat(v.v());
        out.writeInt(v.argb());
        out.writeFloat(v.nx());
        out.writeFloat(v.ny());
        out.writeFloat(v.nz());
      }
      out.writeInt(scene.mesh().triangles().size());
      for (var t : scene.mesh().triangles()) {
        checkpoint.run();
        out.writeInt(t.a());
        out.writeInt(t.b());
        out.writeInt(t.c());
        out.writeUTF(t.lighting().shading().name());
        out.writeUTF(t.lighting().direction().map(Enum::name).orElse(""));
        out.writeInt(t.lighting().lightEmission());
        out.writeBoolean(t.lighting().ambientOcclusion());
        byte[] hash = materials.get(t.material());
        if (hash == null) {
          var material = scene.materials().get(t.material());
          var md = digest();
          try (var m =
              new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), md))) {
            m.writeUTF(material.alpha().name());
            m.writeFloat(material.cutoff() == 0 ? 0 : material.cutoff());
            m.writeUTF(material.cull().name());
            m.writeUTF(material.filter().name());
            m.writeUTF(material.wrap().name());
            var textureHash = pixels.get(material.texture());
            if (textureHash == null) {
              var pd = digest();
              var image = scene.textures().get(material.texture());
              try (var p =
                  new DataOutputStream(
                      new DigestOutputStream(OutputStream.nullOutputStream(), pd))) {
                p.writeInt(image.width());
                p.writeInt(image.height());
                for (int y = 0; y < image.height(); y++) {
                  checkpoint.run();
                  for (int x = 0; x < image.width(); x++) p.writeInt(image.pixel(x, y));
                }
              }
              textureHash = pd.digest();
              pixels.put(material.texture(), textureHash);
            }
            m.write(textureHash);
          }
          hash = md.digest();
          materials.put(t.material(), hash);
        }
        out.write(hash);
      }
    } catch (IOException impossible) {
      throw new IllegalStateException("Could not describe prepared draw inputs", impossible);
    }
    return java.util.HexFormat.of().formatHex(digest.digest());
  }

  private static MessageDigest digest() {
    try {
      return MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException unavailable) {
      throw new IllegalStateException(unavailable);
    }
  }

  static boolean equivalent(GraphicScene current, GraphicScene selected) {
    if (!current.mesh().vertices().equals(selected.mesh().vertices())) return false;
    var before = current.mesh().triangles();
    var after = selected.mesh().triangles();
    if (before.size() != after.size()) return false;
    var checked = new HashSet<Map.Entry<GraphicMaterial, GraphicMaterial>>();
    for (int i = 0; i < before.size(); i++) {
      var a = before.get(i);
      var b = after.get(i);
      if (a.a() != b.a() || a.b() != b.b() || a.c() != b.c() || !a.lighting().equals(b.lighting()))
        return false;
      var materialA = current.materials().get(a.material());
      var materialB = selected.materials().get(b.material());
      if (!checked.add(Map.entry(materialA, materialB))) continue;
      if (materialA.alpha() != materialB.alpha()
          || materialA.cutoff() != materialB.cutoff()
          || materialA.cull() != materialB.cull()
          || materialA.filter() != materialB.filter()
          || materialA.wrap() != materialB.wrap()) return false;
      if (!pixelsEqual(
          current.textures().get(materialA.texture()),
          selected.textures().get(materialB.texture()))) return false;
    }
    return true;
  }

  private static boolean pixelsEqual(GraphicPixels a, GraphicPixels b) {
    if (a.width() != b.width() || a.height() != b.height()) return false;
    for (int y = 0; y < a.height(); y++)
      for (int x = 0; x < a.width(); x++) if (a.pixel(x, y) != b.pixel(x, y)) return false;
    return true;
  }
}
