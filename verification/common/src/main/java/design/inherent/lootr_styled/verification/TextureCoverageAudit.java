package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.resources.ContainerTargets;
import design.inherent.lootr_styled.resources.NativeTrimArtwork;
import design.inherent.lootr_styled.resources.TextureImages;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;

/** Actual reloaded resource bytes and atlas observations; not a world-rendering claim. */
final class TextureCoverageAudit {
  private TextureCoverageAudit() {}

  static JsonArray capture(Minecraft mc, ContainerTargets layout) throws Exception {
    var rows = new JsonArray();
    for (var id :
        layout.additionalArtwork().stream()
            .sorted(java.util.Comparator.comparing(Object::toString))
            .toList()) {
      byte[] actual = NativeBindings.resource(mc, id.toString()),
          before = NativeBindings.lowerResource(mc, id.toString());
      String owner = NativeBindings.resourceOwner(mc, id.toString());
      boolean corrected = NativeTrimArtwork.targets(layout).contains(id);
      if (corrected != owner.equals("lootr_styled/generated"))
        throw new IllegalStateException("Unexpected texture owner: " + id + " " + owner);
      var a = ImageIO.read(new ByteArrayInputStream(before));
      var b = ImageIO.read(new ByteArrayInputStream(actual));
      if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight())
        throw new IllegalStateException("Texture size changed");
      int changed = 0;
      for (int y = 0; y < a.getHeight(); y++)
        for (int x = 0; x < a.getWidth(); x++) {
          int p = a.getRGB(x, y), q = b.getRGB(x, y);
          if ((p >>> 24) != (q >>> 24)) throw new IllegalStateException("Texture alpha changed");
          if (p != q) {
            changed++;
            if (id.path().contains("shulker")
                && !java.util.Set.of(0xff313c3f, 0xff414e50, 0xff526263, 0xff677878, 0xff898d8d)
                    .contains(p)) throw new IllegalStateException("Shulker body changed");
          }
        }
      int expected = corrected ? (id.path().contains("shulker") ? 208 : 256) : 0;
      if (changed != expected)
        throw new IllegalStateException("Wrong changed-pixel count: " + id + " " + changed);
      var row = new JsonObject();
      row.addProperty("resource", id.toString());
      row.addProperty("owner", owner);
      row.addProperty("changedPixels", changed);
      row.addProperty("width", a.getWidth());
      row.addProperty("height", a.getHeight());
      row.addProperty("sourceSha256", TextureImages.hash(before));
      row.addProperty("appliedSha256", TextureImages.hash(actual));
      if (id.path().startsWith("textures/block/")) {
        String sprite = id.namespace() + ":" + id.path().substring(9, id.path().length() - 4);
        String observed = NativeWorld.sprite(mc, sprite);
        if (!observed.equals(sprite))
          throw new IllegalStateException("Texture was not stitched: " + sprite + " " + observed);
        row.addProperty("blockAtlasSprite", observed);
      }
      rows.add(row);
      a.flush();
      b.flush();
    }
    return rows;
  }
}
