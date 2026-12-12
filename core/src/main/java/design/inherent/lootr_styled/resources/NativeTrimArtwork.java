package design.inherent.lootr_styled.resources;

import design.inherent.lootr_styled.ResourceId;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Palette corrections over recognized installed Lootr textures; no upstream pixels are bundled. */
public final class NativeTrimArtwork {
  private NativeTrimArtwork() {}

  private static final Map<Integer, Integer> GOLD =
      Map.of(
          0xff724d21,
          0xffb26411,
          0xff825f30,
          0xffb26411,
          0xffa66c17,
          0xffb26411,
          0xffd28f19,
          0xffdc9613,
          0xffe2a51c,
          0xffe9b115,
          0xfff8cb56,
          0xfffad64a,
          0xfffcf168,
          0xfffdf55f);
  private static final Map<Integer, Integer> SILVER =
      Map.of(
          0xff574f45,
          0xff6b6356,
          0xff61594f,
          0xff6b6356,
          0xff726b61,
          0xff7e7868,
          0xff7f7b6f,
          0xff7e7868,
          0xff89867d,
          0xff8e8a7b,
          0xffa5a497,
          0xffb0afa0,
          0xffd2d2cf,
          0xffb0afa0);
  private static final Map<Integer, Integer> SHULKER =
      Map.of(
          0xff313c3f,
          0xff6b6356,
          0xff414e50,
          0xff7e7868,
          0xff526263,
          0xff8e8a7b,
          0xff677878,
          0xffb0afa0,
          0xff898d8d,
          0xffb0afa0);

  public static Set<ResourceId> targets(ContainerTargets layout) {
    return Set.of(
        ResourceId.parse("lootr:textures/block/gold_planks.png"),
        ResourceId.parse("lootr:textures/block/silver_planks.png"),
        ResourceId.parse(
            layout == ContainerTargets.LEGACY
                ? "lootr:textures/shulker_opened.png"
                : "lootr:textures/entity/shulker_box/normal_opened.png"));
  }

  private record Palette(String digest, Map<Integer, Integer> colors) {}

  private static Palette palette(ResourceId target) {
    return switch (target.toString()) {
      case "lootr:textures/block/gold_planks.png" ->
          new Palette("ba0952fee5147d48d225ea8dce1ae3a093dd1a6104292219a76b65759c0127af", GOLD);
      case "lootr:textures/block/silver_planks.png" ->
          new Palette("3bfe70b9ddefc039df2bb1c12071d840fced62ed4b2ec12f0c1b5f98b249f66a", SILVER);
      case "lootr:textures/shulker_opened.png",
          "lootr:textures/entity/shulker_box/normal_opened.png" ->
          new Palette("22d8c35cc2c35d66186025f60877dd6b66a6f12087631103a29cdf836785fef0", SHULKER);
      default -> throw new IllegalArgumentException("Unsupported native trim target " + target);
    };
  }

  /** An unknown native revision inherits unchanged rather than receiving a guessed mask. */
  static Optional<byte[]> compile(ResourceId target, byte[] source, TextureImages images) {
    var palette = palette(target);
    if (!TextureImages.hash(source).equals(palette.digest())) return Optional.empty();
    images.validate(source);
    try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(source))) {
      var reader = ImageIO.getImageReaders(input).next();
      java.awt.image.BufferedImage decoded;
      try {
        reader.setInput(input, true, true);
        decoded = reader.read(0);
      } finally {
        reader.dispose();
      }
      if (decoded == null) throw new IllegalArgumentException("Cannot decode native trim texture");
      // Indexed PNG palettes cannot represent arbitrary new RGB values through setRGB.
      var image =
          new java.awt.image.BufferedImage(
              decoded.getWidth(), decoded.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
      try {
        for (int y = 0; y < image.getHeight(); y++)
          for (int x = 0; x < image.getWidth(); x++) {
            int before = decoded.getRGB(x, y);
            image.setRGB(x, y, palette.colors().getOrDefault(before, before));
          }
        var output = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", output))
          throw new IllegalArgumentException("Cannot encode native trim texture");
        byte[] bytes = output.toByteArray();
        images.validate(bytes);
        return Optional.of(bytes);
      } finally {
        image.flush();
        decoded.flush();
      }
    } catch (IOException ex) {
      throw new IllegalArgumentException("Cannot prepare native trim texture", ex);
    }
  }
}
