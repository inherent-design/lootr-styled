package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.minecraft.client.ClientEntryFacts;
import design.inherent.reform.owner.ApplicationEffects;
import design.inherent.reform.owner.EditorActor;
import design.inherent.reform.owner.FileOwner;
import design.inherent.reform.owner.OwnerContext;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class StyleEntryFactsTest {
  @TempDir Path config;
  private static final FieldPath ENABLED = FieldPath.ROOT.field("enabled");
  private static final FieldPath ARTWORK = FieldPath.ROOT.field("artwork");

  private final class Fixture implements AutoCloseable {
    final OwnerContext context =
        new OwnerContext(Runnable::run, Runnable::run, () -> {}, OwnerContext.Limits.STANDARD);
    final Path file = config.resolve("lootr_styled/settings.json");
    final EditorActor<ClientSettings> editor;
    final StyleSettingsStore store;

    Fixture() throws Exception {
      Files.createDirectories(file.getParent());
      Files.writeString(file, ClientSettings.STARTER);
      store = new StyleSettingsStore(config);
      var owner =
          new FileOwner<>(
              context,
              store,
              16,
              ApplicationEffects.root(
                  ApplicationEffects.Timing.EXPLICIT_RELOAD, "Reload resources"));
      editor =
          new EditorActor<>(
              context,
              owner.open(context.access(() -> true, () -> true)),
              StyleSettingsStore.DEFINITION,
              StyleSettingsStore.LIMITS,
              store.draftLimits(),
              16);
      editor.load().toCompletableFuture().join();
      assertEquals(EditorActor.Availability.READY, editor.view().availability());
    }

    StyleApplication.Result applied() {
      return new StyleApplication.Result(
          StyleApplication.State.APPLIED,
          StyleApplication.Code.APPLIED,
          "Resources reloaded",
          Optional.of(editor.view().snapshot().orElseThrow().sourceRevision()),
          Optional.of(UUID.randomUUID()),
          List.of());
    }

    ClientEntryFacts facts(FieldPath path, StyleApplication.Result application) {
      return StyleEntryFacts.describe(
          path,
          editor.view(),
          application,
          false,
          store.observedSavedRevision(),
          application.sourceRevision());
    }

    @Override
    public void close() {
      editor.close();
      context.close();
    }
  }

  @Test
  void originalOwnerKeepsDraftSaveAndConfirmedReloadDistinct() throws Exception {
    try (var f = new Fixture()) {
      var applied = f.applied();
      var original = Files.readString(f.file);
      assertTrue(f.facts(ENABLED, applied).status().isEmpty());
      f.editor.setRaw(ENABLED, "false").toCompletableFuture().join();
      assertEquals(
          "Unsaved changes", f.facts(ENABLED, applied).status().orElseThrow().text().getString());
      assertTrue(f.facts(ARTWORK, applied).status().isEmpty());
      assertEquals(original, Files.readString(f.file));
      f.editor.undo().toCompletableFuture().join();
      assertTrue(f.facts(ENABLED, applied).status().isEmpty());
      f.editor.redo().toCompletableFuture().join();
      var saved = f.editor.save().toCompletableFuture().join().receipt().orElseThrow();
      assertEquals(
          design.inherent.reform.owner.CommitReceipt.Persistence.SAVED, saved.persistence());
      assertFalse(ClientSettings.parse(Files.readAllBytes(f.file)).enabled());
      assertFalse(f.editor.view().dirty());
      assertEquals(
          "Saved; reload needed",
          f.facts(ENABLED, applied).status().orElseThrow().text().getString());
      assertTrue(f.facts(ENABLED, f.applied()).status().isEmpty());
    }
  }

  @Test
  void aNewlyObservedSavedSourceCannotReuseAnOldAppliedSuccess() throws Exception {
    try (var f = new Fixture()) {
      var applied = f.applied();
      assertTrue(f.facts(ENABLED, applied).status().isEmpty());
      Files.writeString(f.file, ClientSettings.STARTER.replace("true", "false"));
      f.store.read();
      assertEquals(
          "Saved source changed",
          f.facts(ENABLED, applied).status().orElseThrow().text().getString());
      f.editor.load().toCompletableFuture().join();
      assertEquals(
          "Saved; reload needed",
          f.facts(ENABLED, applied).status().orElseThrow().text().getString());
    }
  }

  @Test
  void missingInvalidAndUnobservedSourcesAreNotPresentedAsSavedOrApplied() throws Exception {
    try (var f = new Fixture()) {
      var applied = f.applied();
      Files.writeString(f.file, "not JSON");
      f.store.read();
      assertTrue(f.store.observedSavedRevision().isEmpty());
      assertEquals(
          "Saved state not confirmed",
          f.facts(ENABLED, applied).status().orElseThrow().text().getString());
      Files.delete(f.file);
      f.store.read();
      assertTrue(f.store.observedSavedRevision().isEmpty());
      assertEquals(
          "Saved state not confirmed",
          f.facts(ENABLED, applied).status().orElseThrow().text().getString());
      Files.writeString(f.file, ClientSettings.STARTER);
      f.store.read();
      var unconfirmed =
          StyleEntryFacts.describe(
              ENABLED,
              f.editor.view(),
              applied,
              false,
              f.store.observedSavedRevision(),
              Optional.empty());
      assertEquals("Reload not confirmed", unconfirmed.status().orElseThrow().text().getString());
      assertFalse(f.editor.view().dirty());
    }
  }

  @Test
  void captionsAndInformationComeFromCachedFactsWithoutReadingOrWritingTheSource()
      throws Exception {
    try (var f = new Fixture()) {
      var applied = f.applied();
      var view = f.editor.view();
      Files.delete(f.file);
      for (var path : StyleEntryFacts.PATHS) {
        var facts =
            StyleEntryFacts.describe(
                path,
                view,
                applied,
                false,
                f.store.observedSavedRevision(),
                applied.sourceRevision());
        assertEquals(
            List.of("Client", "Reload resources"),
            facts.facts().stream().map(x -> x.text().getString()).toList());
        assertEquals(ClientEntryFacts.Icon.RELOAD, facts.facts().get(1).icon());
        assertTrue(
            facts.facts().get(1).help().getString().contains("Saving alone does not reload"));
        assertEquals(2, facts.informationFacts().size());
        assertTrue(facts.status().isEmpty());
      }
      assertFalse(Files.exists(f.file));
      assertThrows(
          IllegalArgumentException.class,
          () ->
              StyleEntryFacts.describe(
                  FieldPath.ROOT.field("invented"),
                  view,
                  applied,
                  false,
                  f.store.observedSavedRevision(),
                  applied.sourceRevision()));
    }
  }

  @Test
  void failuresAndCancellationCannotBePresentedAsAppliedOrRolledBack() throws Exception {
    try (var f = new Fixture()) {
      var original = Files.readString(f.file);
      var revision = f.applied().sourceRevision();
      for (var state :
          List.of(
              StyleApplication.State.FAILED,
              StyleApplication.State.REFUSED,
              StyleApplication.State.CANCELLED,
              StyleApplication.State.UNKNOWN)) {
        var result =
            new StyleApplication.Result(
                state,
                StyleApplication.Code.NATIVE_FAILURE,
                "Recorded reload outcome",
                revision,
                Optional.empty(),
                List.of());
        var facts = f.facts(ENABLED, result);
        assertTrue(facts.status().isPresent());
        assertEquals(
            state == StyleApplication.State.FAILED, facts.status().orElseThrow().failure());
        if (state == StyleApplication.State.CANCELLED)
          assertTrue(
              facts
                  .status()
                  .orElseThrow()
                  .details()
                  .getString()
                  .contains("does not confirm rollback"));
      }
      var pending =
          StyleEntryFacts.describe(
              ENABLED,
              f.editor.view(),
              f.applied(),
              true,
              f.store.observedSavedRevision(),
              f.applied().sourceRevision());
      assertEquals("Reloading resources", pending.status().orElseThrow().text().getString());
      assertEquals(original, Files.readString(f.file));
      assertFalse(f.editor.view().dirty());
    }
  }
}
