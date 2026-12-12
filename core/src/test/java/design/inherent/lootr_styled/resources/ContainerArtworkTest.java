package design.inherent.lootr_styled.resources;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.ResourceId;
import design.inherent.lootr_styled.profile.ClientSettings;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ContainerArtworkTest {
  static List<ResourceId> additions(ContainerTargets target) {
    return (target == ContainerTargets.LEGACY
            ? List.of("shulker", "shulker_opened", "entity/loot_pot", "entity/loot_pot_open")
            : List.of(
                "entity/shulker_box/normal",
                "entity/shulker_box/normal_opened",
                "entity/pot/normal",
                "entity/pot/normal_opened"))
        .stream()
            .map(n -> ResourceId.parse("lootr:textures/" + n + ".png"))
            .collect(
                java.util.stream.Collectors.collectingAndThen(
                    java.util.stream.Collectors.toList(),
                    list -> {
                      var all = new java.util.ArrayList<>(list);
                      for (var n :
                          List.of(
                              "gold_planks",
                              "silver_planks",
                              "suspicious_sand_open",
                              "suspicious_gravel_open"))
                        all.add(ResourceId.parse("lootr:textures/block/" + n + ".png"));
                      return List.copyOf(all);
                    }));
  }

  @Test
  void newArtworkSlotsCompileWithoutPublishingModelsOrVanillaOverrides() throws Exception {
    for (var target : ContainerTargets.values()) {
      var bytes = png();
      var assets = new HashMap<ResourceId, byte[]>();
      var mapping = new com.google.gson.JsonObject();
      for (var id : additions(target)) {
        assertTrue(target.artwork().contains(id), id.toString());
        var source = new ResourceId("sample", id.path());
        assets.put(source, bytes);
        mapping.addProperty(id.toString(), source.toString());
      }
      var profile = new com.google.gson.JsonObject();
      profile.addProperty("format", 1);
      profile.add("artwork", mapping);
      assets.put(
          ResourceId.parse("sample:lootr_styled/profiles/trim.json"),
          profile.toString().getBytes(StandardCharsets.UTF_8));
      var result = compile(target, assets, "sample:trim");
      assertEquals(java.util.Set.copyOf(additions(target)), result.resources().ids());
      for (var id : additions(target))
        try (var in = result.resources().open(id).orElseThrow()) {
          assertArrayEquals(bytes, in.readAllBytes());
        }
      assertEquals(20, target.artwork().size());
    }
  }

  @Test
  void addedTextureMetadataValidatesAndInvalidFramesRefuseTheWholeProfile() throws Exception {
    for (var layout : ContainerTargets.values()) {
      var id = additions(layout).getFirst();
      var meta = new ResourceId(id.namespace(), id.path() + ".mcmeta");
      var image = ResourceId.parse("sample:trim.png");
      var metadata = ResourceId.parse("sample:trim.png.mcmeta");
      var descriptor = ResourceId.parse("sample:lootr_styled/profiles/trim.json");
      var profile = new com.google.gson.JsonObject();
      profile.addProperty("format", 1);
      var mapping = new com.google.gson.JsonObject();
      mapping.addProperty(id.toString(), image.toString());
      mapping.addProperty(meta.toString(), metadata.toString());
      profile.add("artwork", mapping);
      var assets = new HashMap<ResourceId, byte[]>();
      assets.put(image, png());
      assets.put(descriptor, profile.toString().getBytes(StandardCharsets.UTF_8));
      assets.put(
          metadata,
          "{\"animation\":{\"width\":2,\"height\":1,\"frames\":[0,1]}}"
              .getBytes(StandardCharsets.UTF_8));
      assertEquals(
          java.util.Set.of(id, meta), compile(layout, assets, "sample:trim").resources().ids());
      assets.put(metadata, "{\"animation\":{\"frames\":[9]}}".getBytes(StandardCharsets.UTF_8));
      var refused = compile(layout, assets, "sample:trim");
      assertTrue(refused.resources().ids().isEmpty());
      assertEquals(
          PresentationCompiler.ProfileResolution.State.REFUSED,
          refused.selections().orElseThrow().artwork().state());
    }
  }

  @Test
  void newContainerModelsRemainOutsideTheAdmittedModelSurface() throws Exception {
    for (var layout : ContainerTargets.values()) {
      var descriptor = ResourceId.parse("sample:lootr_styled/profiles/trim.json");
      var profile =
          "{\"format\":1,\"models\":{\"lootr:models/block/shulker.json\":\"sample:models/shulker.json\"}}";
      var result =
          PresentationCompiler.compile(
              layout,
              new ClientSettings(
                  true,
                  ResourceId.parse("sample:trim"),
                  ClientSettings.VANILLA,
                  ClientSettings.Fresh.OFF),
              sources(Map.of(descriptor, profile.getBytes(StandardCharsets.UTF_8))),
              null,
              bytes -> fail("Unexpected model"));
      assertTrue(result.resources().ids().isEmpty());
      assertEquals(
          PresentationCompiler.ProfileResolution.State.REFUSED,
          result.selections().orElseThrow().models().state());
    }
  }

  @Test
  void inheritAndDisabledProduceNoTextureOrModelChanges() throws Exception {
    for (var target : ContainerTargets.values()) {
      assertTrue(compile(target, Map.of(), "lootr_styled:vanilla").resources().ids().isEmpty());
      var result =
          PresentationCompiler.compile(
              target,
              new ClientSettings(
                  false, ClientSettings.DEFAULT, ClientSettings.DEFAULT, ClientSettings.Fresh.OFF),
              sources(Map.of()),
              null,
              bytes -> fail("Unexpected model"));
      assertTrue(result.resources().ids().isEmpty());
    }
  }

  static PresentationCompiler.Result compile(
      ContainerTargets target, Map<ResourceId, byte[]> assets, String artwork) {
    return PresentationCompiler.compile(
        target,
        new ClientSettings(
            true, ClientSettings.VANILLA, ResourceId.parse(artwork), ClientSettings.Fresh.OFF),
        sources(assets),
        null,
        bytes -> fail("Unexpected model"));
  }

  static ResourceAccess sources(Map<ResourceId, byte[]> assets) {
    return new ResourceAccess() {
      public Optional<Source> find(ResourceId id) {
        return Optional.ofNullable(assets.get(id))
            .map(b -> new Source(Origin.OTHER, "Test pack", () -> new ByteArrayInputStream(b)));
      }

      public Map<ResourceId, Source> list(String directory) {
        var found = new HashMap<ResourceId, Source>();
        assets.forEach(
            (id, b) -> {
              if (id.path().startsWith(directory)) found.put(id, find(id).orElseThrow());
            });
        return found;
      }
    };
  }

  static byte[] png() throws Exception {
    var image = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_ARGB);
    image.setRGB(0, 0, 0x80123456);
    var out = new ByteArrayOutputStream();
    assertTrue(javax.imageio.ImageIO.write(image, "png", out));
    return out.toByteArray();
  }
}
