package design.inherent.lootr_styled.resources;

import design.inherent.lootr_styled.ResourceId;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import javax.imageio.ImageIO;

/** Reuses installed vanilla-layout pot artwork without changing Lootr's native geometry or trim. */
final class PotTextureAdapter {
  private static final ResourceId BASE =
      ResourceId.parse("minecraft:textures/entity/decorated_pot/decorated_pot_base.png");

  private PotTextureAdapter() {}

  static byte[] adapt(
      ResourceId target,
      byte[] trimmed,
      ResourceInputs inputs,
      TextureImages images,
      List<String> status) {
    if (!target.path().contains("/pot/") && !target.path().contains("/loot_pot")) return trimmed;
    var source = inputs.find(BASE);
    if (source.isEmpty()
        || source.orElseThrow().source().origin() == ResourceAccess.Origin.MINECRAFT)
      return trimmed;
    try {
      byte[] bytes = source.orElseThrow().bytes();
      var size = images.validate(bytes);
      if (size.width() != 32 || size.height() != 32)
        throw new IllegalArgumentException("requires the vanilla 32×32 pot-base layout");
      var metadata = inputs.find(new ResourceId(BASE.namespace(), BASE.path() + ".mcmeta"));
      if (metadata.isPresent()
          && JsonDocuments.object(metadata.orElseThrow().bytes()).has("animation"))
        throw new IllegalArgumentException("animated pot bases are not supported");
      var base = ImageIO.read(new ByteArrayInputStream(bytes));
      var nativeImage = ImageIO.read(new ByteArrayInputStream(trimmed));
      try {
        boolean broken = nativeImage.getWidth() == 64;
        var result =
            new BufferedImage(
                nativeImage.getWidth(), nativeImage.getHeight(), BufferedImage.TYPE_INT_ARGB);
        try {
          var lighting = NativeTrimLighting.plan(target);
          for (int y = 0; y < result.getHeight(); y++)
            for (int x = 0; x < result.getWidth(); x++) {
              int pixel = nativeImage.getRGB(x, y);
              // The broken model reuses the neck UVs, moves the two 14×14 body tiles
              // fourteen pixels right, and adds its own cut-edge strip. Keep that strip.
              int u = !broken || y < 12 ? x : x - 14;
              boolean mapped =
                  !broken || (y < 12 && x < 32) || (y >= 13 && y < 27 && x >= 14 && x < 42);
              if (mapped && (pixel >>> 24) != 0 && !lighting.trim(x, y)) {
                int replacement = base.getRGB(u, y);
                if ((replacement >>> 24) != (pixel >>> 24))
                  throw new IllegalArgumentException(
                      "pot-base alpha does not match the native UV footprint");
                pixel = replacement;
              }
              result.setRGB(x, y, pixel);
            }
          var output = new ByteArrayOutputStream();
          if (!ImageIO.write(result, "png", output))
            throw new IllegalArgumentException("Cannot encode adapted pot texture");
          byte[] adapted = output.toByteArray();
          images.validate(adapted);
          status.add(
              target
                  + ": adapted installed vanilla pot base ("
                  + source.orElseThrow().source().description()
                  + ")");
          return adapted;
        } finally {
          result.flush();
        }
      } finally {
        base.flush();
        nativeImage.flush();
      }
    } catch (ResourceInputs.LimitExceeded ex) {
      throw ex;
    } catch (IOException | IllegalArgumentException ex) {
      status.add(
          target
              + ": pot texture adaptation skipped; native body retained ("
              + ex.getMessage()
              + ")");
      return trimmed;
    }
  }
}
