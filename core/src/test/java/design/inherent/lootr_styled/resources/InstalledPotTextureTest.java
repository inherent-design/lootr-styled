package design.inherent.lootr_styled.resources;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.ResourceId;
import design.inherent.lootr_styled.profile.ClientSettings;
import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Installed resources remain external; no upstream or resource-pack pixels are bundled. */
@EnabledIfSystemProperty(named = "styled.potArtworkPack", matches = ".+")
@EnabledIfSystemProperty(named = "styled.nativeArtworkArchives", matches = ".+")
class InstalledPotTextureTest {
  @Test
  void actualPackTransfersBodyKeepsTrimAndHonorsOffInheritAndExplicitOverrides() throws Exception {
    var baseId = ResourceId.parse("minecraft:textures/entity/decorated_pot/decorated_pot_base.png");
    byte[] base;
    try (var pack = new ZipFile(System.getProperty("styled.potArtworkPack"));
        var in = pack.getInputStream(pack.getEntry("assets/minecraft/" + baseId.path()))) {
      base = in.readAllBytes();
    }
    var donor = ImageIO.read(new ByteArrayInputStream(base));
    for (var path :
        System.getProperty("styled.nativeArtworkArchives").split(java.io.File.pathSeparator)) {
      var layout = path.contains("26.3") ? ContainerTargets.MODERN : ContainerTargets.LEGACY;
      var bytes = new HashMap<ResourceId, byte[]>();
      try (var jar = new ZipFile(path)) {
        for (var id : layout.artwork())
          try (var in =
              jar.getInputStream(jar.getEntry("assets/" + id.namespace() + "/" + id.path()))) {
            bytes.put(id, in.readAllBytes());
          }
      }
      for (var id : layout.defaultArtwork().values())
        try (var in =
            getClass().getResourceAsStream("/assets/" + id.namespace() + "/" + id.path())) {
          bytes.put(id, in.readAllBytes());
        }
      var original = new HashMap<>(bytes);
      bytes.put(baseId, base);
      var off =
          PresentationCompiler.compile(
              layout,
              settings(ClientSettings.DEFAULT, ClientSettings.PotTextures.OFF),
              access(bytes, null),
              null,
              b -> fail("No model"));
      var auto =
          PresentationCompiler.compile(
              layout,
              settings(ClientSettings.DEFAULT, ClientSettings.PotTextures.AUTO),
              access(bytes, null),
              null,
              b -> fail("No model"));
      for (var id : layout.additionalArtwork()) {
        if (!id.path().contains("pot")) continue;
        java.awt.image.BufferedImage before, after;
        try (var in = off.resources().open(id).orElseThrow()) {
          before = ImageIO.read(in);
        }
        byte[] output;
        try (var in = auto.resources().open(id).orElseThrow()) {
          output = in.readAllBytes();
        }
        after = ImageIO.read(new ByteArrayInputStream(output));
        boolean broken = before.getWidth() == 64;
        assertEquals(donor.getRGB(0, 13), after.getRGB(broken ? 14 : 0, 13), id.toString());
        int changed = 0;
        var plan = NativeTrimLighting.plan(id);
        for (int y = 0; y < before.getHeight(); y++)
          for (int x = 0; x < before.getWidth(); x++) {
            assertEquals(before.getRGB(x, y) >>> 24, after.getRGB(x, y) >>> 24);
            if (plan.trim(x, y)) assertEquals(before.getRGB(x, y), after.getRGB(x, y));
            if (before.getRGB(x, y) != after.getRGB(x, y)) changed++;
          }
        assertTrue(changed > 100, "Actual pack body must change");
        assertTrue(auto.status().stream().anyMatch(s -> s.startsWith(id + ": adapted installed")));
        var explicit =
            PresentationCompiler.compile(
                layout,
                settings(ClientSettings.DEFAULT, ClientSettings.PotTextures.AUTO),
                access(bytes, id),
                null,
                b -> {});
        assertFalse(explicit.resources().ids().contains(id), "Explicit Lootr pack wins");
        assertArrayEquals(original.get(id), bytes.get(id));
      }
      var inherit =
          PresentationCompiler.compile(
              layout,
              settings(ClientSettings.VANILLA, ClientSettings.PotTextures.AUTO),
              access(bytes, null),
              null,
              b -> {});
      assertTrue(inherit.resources().ids().isEmpty());
      assertArrayEquals(base, bytes.get(baseId), "Foreign artwork must remain unchanged");
    }
  }

  private static ClientSettings settings(ResourceId artwork, ClientSettings.PotTextures mode) {
    return new ClientSettings(
        true, ClientSettings.VANILLA, artwork, ClientSettings.Fresh.OFF, mode);
  }

  private static ResourceAccess access(Map<ResourceId, byte[]> bytes, ResourceId explicit) {
    return new ResourceAccess() {
      public Optional<Source> find(ResourceId id) {
        return Optional.ofNullable(bytes.get(id))
            .map(
                b ->
                    new Source(
                        id.namespace().equals("lootr") && !id.equals(explicit)
                            ? Origin.LOOTR
                            : Origin.OTHER,
                        "Installed Redecorated Pot/native archive",
                        () -> new ByteArrayInputStream(b)));
      }

      public Map<ResourceId, Source> list(String prefix) {
        return Map.of();
      }
    };
  }
}
