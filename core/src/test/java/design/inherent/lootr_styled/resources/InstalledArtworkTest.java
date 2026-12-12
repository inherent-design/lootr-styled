package design.inherent.lootr_styled.resources;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.ResourceId;
import design.inherent.lootr_styled.profile.*;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/** Opt-in integration against installed upstream archives, never copied into test resources. */
@EnabledIfSystemProperty(named = "styled.nativeArtworkArchives", matches = ".+")
class InstalledArtworkTest {
  @TempDir Path directory;

  @Test
  void actualNativeImagesCompileWithOnlyTrimPixelsChangedAndExportReimports() throws Exception {
    var archives =
        System.getProperty("styled.nativeArtworkArchives").split(java.io.File.pathSeparator);
    assertEquals(4, archives.length, "Supply all four pinned Lootr archives");
    var combinations = new java.util.HashSet<String>();
    for (var path : archives) {
      var layout = path.contains("26.3") ? ContainerTargets.MODERN : ContainerTargets.LEGACY;
      combinations.add(layout + ":" + (path.contains("neoforge") ? "neoforge" : "fabric"));
      var nativeImages = new HashMap<ResourceId, byte[]>();
      try (var archive = new ZipFile(path)) {
        for (var id : layout.artwork()) {
          try (var in =
              archive.getInputStream(
                  archive.getEntry("assets/" + id.namespace() + "/" + id.path()))) {
            nativeImages.put(id, in.readAllBytes());
          }
        }
      }
      var inputs = new HashMap<>(nativeImages);
      for (var id : layout.defaultArtwork().values()) {
        try (var in =
            getClass().getResourceAsStream("/assets/" + id.namespace() + "/" + id.path())) {
          assertNotNull(in);
          inputs.put(id, in.readAllBytes());
        }
      }
      ResourceAccess access =
          new ResourceAccess() {
            public Optional<Source> find(ResourceId id) {
              return Optional.ofNullable(inputs.get(id))
                  .map(
                      bytes ->
                          new Source(
                              id.namespace().equals("lootr") ? Origin.LOOTR : Origin.OTHER,
                              "Installed archive",
                              () -> new ByteArrayInputStream(bytes)));
            }

            public Map<ResourceId, Source> list(String prefix) {
              return Map.of();
            }
          };
      var result =
          PresentationCompiler.compile(
              layout,
              new ClientSettings(
                  true, ClientSettings.VANILLA, ClientSettings.DEFAULT, ClientSettings.Fresh.OFF),
              access,
              null,
              bytes -> fail("Texture-only selection cannot publish a model"));
      assertEquals(18, result.resources().ids().size(), () -> result.status().toString());
      for (var overridden : NativeTrimArtwork.targets(layout)) {
        ResourceAccess pack =
            new ResourceAccess() {
              public Optional<Source> find(ResourceId id) {
                if (id.equals(overridden))
                  return Optional.of(
                      new Source(
                          Origin.OTHER,
                          "Explicit Lootr texture",
                          () -> new ByteArrayInputStream(inputs.get(id))));
                return access.find(id);
              }

              public Map<ResourceId, Source> list(String prefix) {
                return Map.of();
              }
            };
        var kept =
            PresentationCompiler.compile(
                layout,
                new ClientSettings(
                    true, ClientSettings.VANILLA, ClientSettings.DEFAULT, ClientSettings.Fresh.OFF),
                pack,
                null,
                bytes -> fail("Unexpected model"));
        assertFalse(kept.resources().ids().contains(overridden));
        assertEquals(17, kept.resources().ids().size());
        byte[] original = inputs.get(overridden);
        inputs.put(overridden, java.util.Arrays.copyOf(original, original.length + 1));
        var unknown =
            PresentationCompiler.compile(
                layout,
                new ClientSettings(
                    true, ClientSettings.VANILLA, ClientSettings.DEFAULT, ClientSettings.Fresh.OFF),
                access,
                null,
                bytes -> fail("Unexpected model"));
        assertFalse(unknown.resources().ids().contains(overridden));
        assertEquals(17, unknown.resources().ids().size());
        assertTrue(
            unknown.status().stream().anyMatch(line -> line.contains("unrecognized native trim")));
        inputs.put(overridden, original);
      }
      for (var id : NativeTrimArtwork.targets(layout)) {
        var before = ImageIO.read(new ByteArrayInputStream(nativeImages.get(id)));
        byte[] output;
        try (var in = result.resources().open(id).orElseThrow()) {
          output = in.readAllBytes();
        }
        var after = ImageIO.read(new ByteArrayInputStream(output));
        assertEquals(before.getWidth(), after.getWidth());
        assertEquals(before.getHeight(), after.getHeight());
        int changed = 0;
        var allowed =
            (id.path().contains("shulker") && id.path().contains("opened"))
                ? java.util.Set.of(0xff313c3f, 0xff414e50, 0xff526263, 0xff677878, 0xff898d8d)
                : id.path().contains("shulker") || id.path().contains("pot")
                    ? (id.path().contains("_open")
                        ? java.util.Set.of(0xff6b6356, 0xff7e7868, 0xff8e8a7b, 0xffb0afa0)
                        : java.util.Set.of(
                            0xffb26411, 0xffdc9613, 0xffe9b115, 0xfffad64a, 0xfffdf55f))
                    : id.path().contains("gold")
                        ? java.util.Set.of(
                            0xff724d21,
                            0xff825f30,
                            0xffa66c17,
                            0xffd28f19,
                            0xffe2a51c,
                            0xfff8cb56,
                            0xfffcf168)
                        : java.util.Set.of(
                            0xff574f45,
                            0xff61594f,
                            0xff726b61,
                            0xff7f7b6f,
                            0xff89867d,
                            0xffa5a497,
                            0xffd2d2cf);
        for (int y = 0; y < before.getHeight(); y++)
          for (int x = 0; x < before.getWidth(); x++) {
            int a = before.getRGB(x, y), b = after.getRGB(x, y);
            assertEquals(a >>> 24, b >>> 24, "Alpha must survive");
            if (a != b) {
              assertTrue(allowed.contains(a), "A body pixel changed");
              changed++;
            }
            if (!allowed.contains(a)) assertEquals(a, b);
          }
        int expected =
            id.path().contains("shulker")
                ? (id.path().contains("opened") ? 208 : 165)
                : id.path().contains("pot") ? (id.path().contains("_open") ? 94 : 108) : 256;
        assertEquals(expected, changed, id.toString());
        if (id.path().contains("pot") || id.path().contains("shulker")) {
          String expectedPixels =
              id.path().contains("shulker")
                  ? (id.path().contains("opened")
                      ? "4f9b0a24903e6800c660daa8933a274b72c4c728995af002547c3434b2e52247"
                      : "5f65d814bd5c4a7bc5eaccc3e13685ee2bd41f37cc118c6aeef77335497af937")
                  : (id.path().contains("_open")
                      ? "8f4f18e48fba8f3beb2ca6e6e5e384cad75c72ea47e1460a730a62cec785424e"
                      : "2b7861f3388aa3ad02c7c7d2cd3581be01af0a01ca8ac1cc23c1ff120c468601");
          var rgba = new java.io.ByteArrayOutputStream();
          for (int y = 0; y < after.getHeight(); y++)
            for (int x = 0; x < after.getWidth(); x++) {
              int pixel = after.getRGB(x, y);
              rgba.write(pixel >>> 16);
              rgba.write(pixel >>> 8);
              rgba.write(pixel);
              rgba.write(pixel >>> 24);
            }
          assertEquals(expectedPixels, TextureImages.hash(rgba.toByteArray()), "Approved B pixels");
        }
        inputs.put(id, output);
      }
      for (var id : layout.additionalArtwork())
        if (!NativeTrimArtwork.targets(layout).contains(id))
          assertFalse(result.resources().ids().contains(id), "Suspicious appearance inherits");
      var config = new ProfileDirectory(directory.resolve(Path.of(path).getFileName().toString()));
      var copy = ProfileExporter.exportArtwork(config, layout, access);
      var profile =
          ProfileCodec.parse(
              ResourceId.parse("lootr_styled_local:artwork-copy"),
              java.nio.file.Files.readAllBytes(copy.resolve("profile.json")));
      assertEquals(20, profile.artwork().size());
      try (var local = LocalFiles.open(config.root())) {
        var imported =
            PresentationCompiler.compile(
                layout,
                new ClientSettings(
                    true, ClientSettings.VANILLA, profile.id(), ClientSettings.Fresh.OFF),
                ContainerArtworkTest.sources(Map.of()),
                local,
                bytes -> fail("Unexpected model"));
        assertEquals(layout.artwork(), imported.resources().ids());
        for (var id : layout.artwork())
          try (var in = imported.resources().open(id).orElseThrow()) {
            assertArrayEquals(inputs.get(id), in.readAllBytes());
          }
        local.validateCurrent();
      }
    }
    assertEquals(4, combinations.size());
  }

  private static int findX(java.awt.image.BufferedImage image, int color) {
    for (int y = 0; y < image.getHeight(); y++)
      for (int x = 0; x < image.getWidth(); x++) if (image.getRGB(x, y) == color) return x;
    throw new AssertionError("Missing source trim color");
  }

  private static int findY(java.awt.image.BufferedImage image, int color) {
    for (int y = 0; y < image.getHeight(); y++)
      for (int x = 0; x < image.getWidth(); x++) if (image.getRGB(x, y) == color) return y;
    throw new AssertionError("Missing source trim color");
  }
}
