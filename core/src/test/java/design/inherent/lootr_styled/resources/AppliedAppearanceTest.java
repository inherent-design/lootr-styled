package design.inherent.lootr_styled.resources;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.profile.ClientSettings;
import java.util.List;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

final class AppliedAppearanceTest {
  @Test
  void reuseRequiresCurrentEffectiveBytesRatherThanTheSameRequestedSettings() throws Exception {
    for (var target : ContainerTargets.values()) {
      var source = BarrelPreviewInputsTest.inputs(target);
      var compiled =
          PresentationCompiler.compile(target, ClientSettings.DEFAULTS, source, null, bytes -> {});
      var applied =
          AppliedAppearance.capture(
              target,
              ClientSettings.DEFAULTS,
              compiled,
              source,
              bytes -> {},
              EmfSupport.ABSENT,
              () -> {});
      for (boolean first : List.of(false, true))
        for (boolean second : List.of(false, true)) {
          var chest =
              ChestPreviewInputs.capture(
                  target,
                  new ChestPreviewInputs.Subject(ClientSettings.DEFAULTS, first, second, .37125f),
                  source,
                  null,
                  bytes -> {},
                  EmfSupport.ABSENT,
                  true,
                  () -> {});
          var barrel =
              BarrelPreviewInputs.capture(
                  target,
                  new BarrelPreviewInputs.Subject(ClientSettings.DEFAULTS, first, second),
                  source,
                  null,
                  bytes -> {},
                  EmfSupport.ABSENT,
                  true,
                  () -> {});
          assertTrue(applied.matches(chest, () -> {}));
          assertTrue(applied.matches(barrel, () -> {}));
        }
      var off =
          new ClientSettings(
              true, ClientSettings.DEFAULT, ClientSettings.DEFAULT, ClientSettings.Fresh.OFF);
      var equivalent =
          ChestPreviewInputs.capture(
              target,
              new ChestPreviewInputs.Subject(off, false, false, .37125f),
              source,
              null,
              bytes -> {},
              EmfSupport.ABSENT,
              true,
              () -> {});
      assertNotEquals(applied.settings(), equivalent.subject().settings());
      assertTrue(
          applied.matches(equivalent, () -> {}),
          "An inactive requested choice must not force a duplicate scene");
      var texture = target.defaultArtwork().get(target.chestArtwork(false, false));
      var replacement = target.defaultArtwork().get(target.chestArtwork(false, true));
      source.put(
          texture, BarrelPreviewInputsTest.bundled(replacement), ResourceAccess.Origin.OTHER);
      var changed =
          ChestPreviewInputs.capture(
              target,
              new ChestPreviewInputs.Subject(ClientSettings.DEFAULTS, false, false, .37125f),
              source,
              null,
              bytes -> {},
              EmfSupport.ABSENT,
              true,
              () -> {});
      assertEquals(applied.settings(), changed.subject().settings());
      assertFalse(
          applied.matches(changed, () -> {}),
          "Same selected IDs must not hide changed artwork bytes");
      assertThrows(
          CancellationException.class,
          () ->
              applied.matches(
                  applied.chest(false, false, 0),
                  () -> {
                    throw new CancellationException("retired");
                  }));
    }
  }

  @Test
  void currentAppearanceRetainsTheAppliedBytesAfterSourcesChangeOrRetire() throws Exception {
    for (var target : ContainerTargets.values()) {
      var source = BarrelPreviewInputsTest.inputs(target);
      var compiled =
          PresentationCompiler.compile(
              target,
              ClientSettings.DEFAULTS,
              source,
              null,
              bytes -> BlockModels.validate(JsonDocuments.object(bytes)));
      var applied =
          AppliedAppearance.capture(
              target,
              ClientSettings.DEFAULTS,
              compiled,
              source,
              bytes -> BlockModels.validate(JsonDocuments.object(bytes)),
              EmfSupport.ABSENT,
              () -> {});
      source.sources.clear();
      source.opening =
          () -> {
            throw new AssertionError("Applied preview reread a retired source");
          };
      assertEquals(ClientSettings.DEFAULTS, applied.settings());
      assertTrue(
          applied.bytes() > 0 && applied.bytes() <= FrozenResources.DEFAULT_LIMITS.maxBytes());
      for (boolean first : new boolean[] {false, true})
        for (boolean second : new boolean[] {false, true}) {
          var chest = applied.chest(first, second, .75f);
          assertEquals(.75f, chest.subject().lid());
          assertEquals(0, applied.chest(first, second, 0).subject().lid());
          assertSame(chest.resources(), applied.chest(first, second, 1).resources());
          try (var bytes = chest.resources().open(chest.texture()).orElseThrow()) {
            assertTrue(bytes.readAllBytes().length > 0);
          }
          var barrel = applied.barrel(first, second);
          assertEquals(first, barrel.subject().looted());
          assertEquals(second, barrel.subject().open());
          try (var bytes = barrel.resources().open(barrel.barrel().target()).orElseThrow()) {
            assertTrue(bytes.readAllBytes().length > 0);
          }
        }
    }
  }

  @Test
  void cancelledCaptureNeverPublishesAPartialCurrentAppearance() throws Exception {
    var target = ContainerTargets.LEGACY;
    var source = BarrelPreviewInputsTest.inputs(target);
    var compiled =
        PresentationCompiler.compile(target, ClientSettings.DEFAULTS, source, null, bytes -> {});
    assertThrows(
        CancellationException.class,
        () ->
            AppliedAppearance.capture(
                target,
                ClientSettings.DEFAULTS,
                compiled,
                source,
                bytes -> {},
                EmfSupport.ABSENT,
                () -> {
                  throw new CancellationException("Retired reload");
                }));
  }
}
