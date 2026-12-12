package design.inherent.lootr_styled.resources;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.ResourceId;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class PotTextureAdapterTest {
  private static final ResourceId BASE =
      ResourceId.parse("minecraft:textures/entity/decorated_pot/decorated_pot_base.png");
  private static final ResourceId POT = ResourceId.parse("lootr:textures/entity/loot_pot.png");
  private static final ResourceId BROKEN =
      ResourceId.parse("lootr:textures/entity/loot_pot_open.png");

  private static byte[] image(int width, int height, boolean transparent) throws Exception {
    var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    for (int y = 0; y < height; y++)
      for (int x = 0; x < width; x++)
        image.setRGB(x, y, (transparent ? 0 : 0xff000000) | x << 8 | y);
    var output = new ByteArrayOutputStream();
    ImageIO.write(image, "png", output);
    return output.toByteArray();
  }

  @Test
  void adaptationTransfersBodyAndKeepsTrimAlphaAndBrokenCutEdges() throws Exception {
    byte[] base = image(32, 32, false);
    for (var target : java.util.List.of(POT, BROKEN)) {
      boolean broken = target.equals(BROKEN);
      byte[] original = image(broken ? 64 : 32, 32, false);
      var before = ImageIO.read(new ByteArrayInputStream(original));
      var status = new ArrayList<String>();
      var after =
          ImageIO.read(
              new ByteArrayInputStream(
                  PotTextureAdapter.adapt(
                      target,
                      original,
                      new ResourceInputs(ContainerArtworkTest.sources(Map.of(BASE, base))),
                      new TextureImages(),
                      status)));
      var source = ImageIO.read(new ByteArrayInputStream(base));
      assertEquals(source.getRGB(8, 3), after.getRGB(8, 3));
      if (broken) {
        assertEquals(source.getRGB(0, 13), after.getRGB(14, 13));
        assertEquals(before.getRGB(0, 27), after.getRGB(0, 27));
      } else assertEquals(source.getRGB(3, 20), after.getRGB(3, 20));
      var plan = NativeTrimLighting.plan(target);
      for (int y = 0; y < before.getHeight(); y++)
        for (int x = 0; x < before.getWidth(); x++) {
          assertEquals(before.getRGB(x, y) >>> 24, after.getRGB(x, y) >>> 24);
          if (plan.trim(x, y)) assertEquals(before.getRGB(x, y), after.getRGB(x, y));
        }
      assertTrue(status.stream().anyMatch(s -> s.contains("adapted installed vanilla pot base")));
    }
  }

  @Test
  void unsupportedSizeAnimationAndAlphaRetainTheCompleteInput() throws Exception {
    byte[] original = image(32, 32, false);
    for (var resources :
        java.util.List.of(
            Map.of(BASE, image(64, 64, false)),
            Map.of(BASE, image(32, 32, true)),
            Map.of(
                BASE,
                image(32, 32, false),
                new ResourceId(BASE.namespace(), BASE.path() + ".mcmeta"),
                "{\"animation\":{}}".getBytes(java.nio.charset.StandardCharsets.UTF_8)))) {
      var status = new ArrayList<String>();
      assertArrayEquals(
          original,
          PotTextureAdapter.adapt(
              POT,
              original,
              new ResourceInputs(ContainerArtworkTest.sources(resources)),
              new TextureImages(),
              status));
      assertTrue(status.stream().anyMatch(s -> s.contains("adaptation skipped")));
    }
  }

  @Test
  void missingSourceAndUnrelatedTargetDoNotCreateAdaptation() throws Exception {
    byte[] original = image(32, 32, false);
    var status = new ArrayList<String>();
    var inputs = new ResourceInputs(ContainerArtworkTest.sources(Map.of()));
    assertArrayEquals(
        original, PotTextureAdapter.adapt(POT, original, inputs, new TextureImages(), status));
    assertArrayEquals(
        original,
        PotTextureAdapter.adapt(
            ResourceId.parse("lootr:textures/shulker.png"),
            original,
            inputs,
            new TextureImages(),
            status));
    assertTrue(status.isEmpty());
  }
}
