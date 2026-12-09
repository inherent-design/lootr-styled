package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import design.inherent.lootr_styled.ResourceId;
import design.inherent.lootr_styled.client.ClientRuntime;
import design.inherent.lootr_styled.client.NativeUi;
import design.inherent.lootr_styled.client.StylePreferences;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.minecraft.client.*;
import design.inherent.reform.presentation.DestinationId;
import design.inherent.reform.presentation.graphics.GraphicLimits;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/**
 * Real export/edit-copy discovery, read-only audition, explicit role selection, and application.
 */
final class CreatorJourneyProbe {
  private enum Phase {
    OPEN,
    EXPORTED,
    RELOADED,
    SEARCHED,
    INSPECTED,
    SUBJECT,
    TRY,
    ARTWORK_ONLY,
    PREVIEW,
    SELECTED_MODELS,
    SELECTED,
    SAVE,
    SAVED,
    APPLIED_SUBJECT,
    APPLIED,
    CLOSED
  }

  private final ClientEditingWorkflow workflow;
  private final boolean barrel;
  private final ClientGraphicHost host;
  private final Screen root, parent;
  private final Path settings, configuration;
  private final byte[] saved;
  private final BasicFileAttributes initialFile;
  private boolean writeEntered;
  private UUID beforeSaveGeneration;
  private final Set<Path> existing;
  private final UUID initialGeneration;
  private final CompletableFuture<?> admission;
  private ClientEditor<ClientSettings> editor;
  private CompletableFuture<?> pending;
  private Path exported;
  private String profileId;
  private Phase phase = Phase.OPEN;
  private int ticks, containerNavigation;
  private FrameCapture capture;
  private Object observedContent;
  private JsonArray preparedScenes;
  private final boolean guideMedia;
  private final JsonObject result = new JsonObject();
  private final JsonArray images = new JsonArray();

  CreatorJourneyProbe(Minecraft mc) throws Exception {
    parent = NativeUi.current();
    barrel = Files.exists(mc.gameDirectory.toPath().resolve(".lootr-styled-creator-barrel"));
    guideMedia = Files.exists(mc.gameDirectory.toPath().resolve(".lootr-styled-guide-media"));
    configuration = ClientRuntime.configuration().root();
    settings = configuration.resolve("settings.json");
    saved = Files.readAllBytes(settings);
    initialFile = Files.readAttributes(settings, BasicFileAttributes.class);
    initialGeneration = PreviewProbeAccess.generation(PreviewProbeAccess.activePack());
    try (var directories = Files.list(configuration)) {
      existing = Set.copyOf(directories.filter(Files::isDirectory).toList());
    }
    workflow = StylePreferences.open(parent);
    root = workflow.screen();
    NativeUi.open(root);
    host =
        workflow.graphics(new GraphicLimits(16L << 20, 32L << 20, 16L << 20, 256, 128L << 20), 2);
    admission =
        WorkflowReveal.view(
                workflow,
                StyleSettingsStore.DEFINITION,
                DestinationId.parse("lootr_styled:profiles_page"))
            .thenAccept(value -> editor = value);
    result.add("captures", images);
    result.addProperty("subject", barrel ? "barrel" : "chest");
    result.addProperty(
        "scope",
        "Native export action and native profile inspection/audition; PNG marker is an automated editor simulation in the owned copy. No implicit selection/save before explicit role selection and Save/reload. No external image-editor application or world acceptance.");
  }

  JsonObject tick(Minecraft mc) throws Exception {
    if (++ticks > 600)
      throw new IllegalStateException("Creator journey timed out: " + observations());
    if (!admission.isDone()) return null;
    admission.join();
    if (pending != null && !pending.isDone()) return null;
    if (pending != null) pending.join();
    if (!writeEntered) {
      var observed = Files.readAttributes(settings, BasicFileAttributes.class);
      if (!Arrays.equals(saved, Files.readAllBytes(settings))
          || !initialFile.lastModifiedTime().equals(observed.lastModifiedTime())
          || !java.util.Objects.equals(initialFile.fileKey(), observed.fileKey()))
        throw new IllegalStateException(
            "Export, inspection, audition, or selection wrote the settings file");
    }
    if (phase != Phase.CLOSED
        && (NativeUi.current() != root || workflow.editor(StyleSettingsStore.DEFINITION) != editor))
      throw new IllegalStateException("Creator journey replaced its editor or root");
    switch (phase) {
      case OPEN -> {
        if (!editor.canSubmit() || !UiProbe.hasButton(root, "Export editable artwork")) return null;
        var action = UiProbe.button(root, "Export editable artwork");
        if (!action.active) return null;
        if (guideMedia && !comparisonReady(1)) return null;
        if (guideMedia && (!reveal(action) || !image(mc, "creator-export-action"))) return null;
        NativeBindings.press(action);
        next(Phase.EXPORTED);
      }
      case EXPORTED -> {
        var operation =
            workflow.operationInspection().flatMap(value -> value.observedOperation()).orElse(null);
        if (operation == null || !operation.terminal()) return null;
        result.addProperty("exportOperationState", operation.state().name());
        try (var directories = Files.list(configuration)) {
          var added =
              directories
                  .filter(Files::isDirectory)
                  .filter(value -> !existing.contains(value))
                  .toList();
          if (added.size() != 1)
            throw new IllegalStateException(
                "Export did not create exactly one owned new copy: " + added);
          exported = added.getFirst();
        }
        if (!Files.isRegularFile(exported.resolve("profile.json"))
            || !Files.isRegularFile(exported.resolve("SOURCES.json")))
          throw new IllegalStateException("Export lacks its descriptor or provenance");
        profileId = "lootr_styled_local:" + exported.getFileName();
        result.addProperty("exportedDirectory", exported.toString());
        result.addProperty("profileId", profileId);
        result.addProperty(
            "originalCopiesRetained", existing.stream().allMatch(Files::isDirectory));
        if (!initialGeneration.equals(
            PreviewProbeAccess.generation(PreviewProbeAccess.activePack())))
          throw new IllegalStateException("Export unexpectedly reloaded resources");
        if (!image(mc, "creator-export")) return null;
        markCopiedTexture();
        pending = mc.reloadResourcePacks();
        next(Phase.RELOADED);
      }
      case RELOADED -> {
        if (initialGeneration.equals(
            PreviewProbeAccess.generation(PreviewProbeAccess.activePack()))) return null;
        pending =
            WorkflowReveal.view(
                workflow,
                StyleSettingsStore.DEFINITION,
                DestinationId.parse("lootr_styled:profiles_page"));
        next(Phase.SEARCHED);
      }
      case SEARCHED -> {
        var query =
            UiProbe.children(root).stream()
                .filter(EditBox.class::isInstance)
                .map(EditBox.class::cast)
                .filter(value -> value.getMessage().getString().equals("Search profiles"))
                .findFirst()
                .orElse(null);
        if (query == null) return null;
        if (!query.getValue().equals(profileId)) {
          query.setValue(profileId);
          return null;
        }
        var list = profileList();
        if (list == null || !list.active || !UiProbe.focusControl(root, list)) return null;
        if (!NativeBindings.key(root, "key.keyboard.down"))
          throw new IllegalStateException("Profile list refused Down");
        next(Phase.INSPECTED);
      }
      case INSPECTED -> {
        var list = profileList();
        if (list == null || !NativeBindings.narration(list).contains("Artwork copy")) return null;
        result.addProperty("inspectedNarration", NativeBindings.narration(list));
        if (!NativeBindings.key(root, "key.keyboard.enter"))
          throw new IllegalStateException("Profile list refused Enter");
        next(Phase.SUBJECT);
      }
      case SUBJECT -> {
        if (guideMedia && containerNavigation == 0 && !image(mc, "creator-profile-inspected"))
          return null;
        var list =
            UiProbe.children(root).stream()
                .filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast)
                .filter(value -> value.getMessage().getString().equals("Container"))
                .findFirst()
                .orElse(null);
        if (list == null || !UiProbe.focusControl(root, list)) return null;
        if (containerNavigation == 0) {
          if (!NativeBindings.key(root, "key.keyboard.home"))
            throw new IllegalStateException("Container list refused Home");
          containerNavigation++;
        } else if (containerNavigation == 1 && !barrel) {
          if (!NativeBindings.key(root, "key.keyboard.down"))
            throw new IllegalStateException("Container list refused Down");
          containerNavigation++;
        } else {
          if (!NativeBindings.narration(list)
              .contains("Container. " + (barrel ? "Barrel" : "Chest"))) return null;
          if (!NativeBindings.key(root, "key.keyboard.enter"))
            throw new IllegalStateException("Container list refused Enter");
          result.addProperty(
              barrel ? "barrelAcceptedByNativeList" : "chestAcceptedByNativeList", true);
          next(Phase.TRY);
        }
      }
      case TRY -> {
        if (!UiProbe.hasButton(root, "Try for Artwork")
            || !UiProbe.button(root, "Try for Artwork").active) return null;
        NativeBindings.press(UiProbe.button(root, "Try for Artwork"));
        next(barrel ? Phase.ARTWORK_ONLY : Phase.PREVIEW);
      }
      case ARTWORK_ONLY -> {
        if (!comparisonReady(1) && !comparisonReady(2)) return null;
        requirePreviewChoices(ClientSettings.parse(saved).models().toString(), profileId);
        for (int i = 0; i < preparedScenes.size(); i++)
          if (markerPixels(i) != 0)
            throw new IllegalStateException("Artwork-only audition used the new model surface");
        if (!image(mc, "creator-artwork-only")) return null;
        result.addProperty("artworkAloneDoesNotSelectCustomModelBinding", true);
        if (!UiProbe.hasButton(root, "Try for Models")
            || !UiProbe.button(root, "Try for Models").active) return null;
        NativeBindings.press(UiProbe.button(root, "Try for Models"));
        next(Phase.PREVIEW);
      }
      case PREVIEW -> {
        if (!comparisonReady(2)) return null;
        var baseline = ClientSettings.parse(saved);
        requirePreviewChoices(
            barrel ? profileId : baseline.models().toString(),
            barrel ? baseline.artwork().toString() : profileId);
        if (barrel) {
          if (markerPixels(0) != 0 || markerPixels(1) <= 0)
            throw new IllegalStateException("Models audition did not isolate the new surface to B");
          result.addProperty("modelsAuditionUsesNewSurface", true);
        }
        if (!image(mc, "creator-artwork-preview")) return null;
        var candidate =
            editor.view().snapshot().orElseThrow().inspect().candidate().orElseThrow().value();
        if (!candidate.equals(ClientSettings.parse(saved)))
          throw new IllegalStateException("Trying artwork changed the settings draft");
        result.addProperty("auditionSameOriginalDraftAndFile", true);
        result.addProperty("twoPanesForEditedCopy", true);
        result.addProperty("sourceFileStableBeforeSave", true);
        var action = UiProbe.button(root, barrel ? "Select for Models" : "Select for Artwork");
        if (!action.active)
          throw new IllegalStateException("The inspected copy cannot be selected for its role");
        NativeBindings.press(action);
        next(barrel ? Phase.SELECTED_MODELS : Phase.SELECTED);
      }
      case SELECTED_MODELS -> {
        if (!editor.canSubmit()) return null;
        var candidate =
            editor.view().snapshot().orElseThrow().inspect().candidate().orElseThrow().value();
        var original = ClientSettings.parse(saved);
        if (!candidate.models().toString().equals(profileId)) return null;
        if (!candidate.artwork().equals(original.artwork())
            || candidate.enabled() != original.enabled()
            || candidate.fresh() != original.fresh())
          throw new IllegalStateException("Select for Models changed another setting");
        result.addProperty("explicitSelectOnlyModels", true);
        var action = UiProbe.button(root, "Select for Artwork");
        if (!action.active) return null;
        NativeBindings.press(action);
        next(Phase.SELECTED);
      }
      case SELECTED -> {
        if (!editor.canSubmit()) return null;
        var candidate =
            editor.view().snapshot().orElseThrow().inspect().candidate().orElseThrow().value();
        var original = ClientSettings.parse(saved);
        if (!candidate.artwork().toString().equals(profileId)) return null;
        if (candidate.enabled() != original.enabled()
            || !(barrel
                ? candidate.models().toString().equals(profileId)
                : candidate.models().equals(original.models()))
            || candidate.fresh() != original.fresh())
          throw new IllegalStateException("Select for Artwork changed another setting");
        result.addProperty("explicitSelectOnlyArtwork", true);
        if (barrel) result.addProperty("explicitSelectBothRoles", true);
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(Phase.SAVE);
      }
      case SAVE -> {
        if (!UiProbe.hasButton(root, "Save and reload resources")) return null;
        var action = UiProbe.button(root, "Save and reload resources");
        if (!action.active) return null;
        beforeSaveGeneration = PreviewProbeAccess.generation(PreviewProbeAccess.activePack());
        writeEntered = true;
        NativeBindings.press(action);
        next(Phase.SAVED);
      }
      case SAVED -> {
        var operation =
            workflow.operationInspection().flatMap(value -> value.observedOperation()).orElse(null);
        if (operation == null
            || !operation.operation().toString().equals("lootr_styled:save_reload")
            || !operation.terminal()) return null;
        result.addProperty("saveOperationState", operation.state().name());
        var written = ClientRuntime.settingsStore().read();
        var value = written.candidate().orElseThrow().value();
        if (!value.artwork().toString().equals(profileId))
          throw new IllegalStateException("The explicit save did not persist the selected Artwork");
        if (barrel && !value.models().toString().equals(profileId))
          throw new IllegalStateException("The explicit save did not persist the selected Models");
        var publication = PreviewProbeAccess.publishedProfiles();
        if (!publication.getAsJsonObject("artwork").get("effective").getAsString().equals(profileId)
            || beforeSaveGeneration.equals(
                PreviewProbeAccess.generation(PreviewProbeAccess.activePack())))
          throw new IllegalStateException("The explicit reload did not apply the selected copy");
        if (barrel
            && !publication
                .getAsJsonObject("models")
                .get("effective")
                .getAsString()
                .equals(profileId))
          throw new IllegalStateException(
              "The explicit reload did not apply the custom model binding");
        if (!PreviewProbeAccess.settingsRevision().equals(written.revision()))
          throw new IllegalStateException(
              "The applied generation did not consume the exact saved revision");
        result.addProperty("savedRevision", written.revision());
        result.add("appliedProfiles", publication);
        result.addProperty("savedAndAppliedExactSource", true);
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        containerNavigation = 0;
        next(Phase.APPLIED_SUBJECT);
      }
      case APPLIED_SUBJECT -> {
        var list =
            UiProbe.children(root).stream()
                .filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast)
                .filter(value -> value.getMessage().getString().equals("Container"))
                .findFirst()
                .orElse(null);
        if (list == null || !UiProbe.focusControl(root, list)) return null;
        if (containerNavigation == 0) {
          NativeBindings.key(root, "key.keyboard.home");
          containerNavigation++;
        } else if (containerNavigation == 1 && !barrel) {
          NativeBindings.key(root, "key.keyboard.down");
          containerNavigation++;
        } else {
          if (!NativeBindings.narration(list)
              .contains("Container. " + (barrel ? "Barrel" : "Chest"))) return null;
          if (!NativeBindings.key(root, "key.keyboard.enter"))
            throw new IllegalStateException("Applied Container list refused Enter");
          next(Phase.APPLIED);
        }
      }
      case APPLIED -> {
        if (!comparisonReady(1)) return null;
        if (barrel) {
          if (markerPixels(0) <= 0)
            throw new IllegalStateException("Applied A did not retain the new barrel surface");
          result.addProperty("appliedUsesNewSurface", true);
        }
        var field = ClientGraphicHost.class.getDeclaredField("views");
        field.setAccessible(true);
        var views = (java.util.Map<?, ?>) field.get(host);
        var current =
            views.values().stream()
                .map(value -> (ClientGraphicHost.View<?, ?>) value)
                .filter(value -> value.snapshot().visible())
                .findFirst()
                .orElseThrow();
        var graphic = ((GraphicPreparation.Ready) current.preparation().orElseThrow()).graphic();
        if (graphic.facts().stream()
            .noneMatch(
                fact ->
                    fact.id().toString().equals("lootr_styled:preview/artwork_effective")
                        && fact.value().equals(profileId)))
          throw new IllegalStateException("Current A does not identify the newly applied Artwork");
        if (!image(mc, "creator-applied")) return null;
        result.addProperty("appliedAOnly", true);
        result.addProperty(
            "savedFileSha256",
            design.inherent.lootr_styled.resources.TextureImages.hash(
                Files.readAllBytes(settings)));
        workflow.close();
        NativeUi.open(parent);
        next(Phase.CLOSED);
      }
      case CLOSED -> {
        if (host.nativeOwnership().bytes() != 0
            || host.retainedInput().bytes() != 0
            || host.retainedOutput().bytes() != 0) return null;
        if (host.nativeOwnership().resources() != 0
            || host.retainedInput().resources() != 0
            || host.retainedOutput().resources() != 0
            || host.releaseFailureCount() != 0)
          throw new IllegalStateException("Creator preview did not fully retire");
        result.addProperty("allFinalLedgersZero", true);
        result.addProperty("complete", true);
        CompositionProbeAccess.clear();
        return result;
      }
    }
    return null;
  }

  private void markCopiedTexture() throws Exception {
    if (barrel) {
      markCopiedBarrel();
      return;
    }
    var legacy = exported.resolve("assets/lootr/textures/chest.png");
    var modern = exported.resolve("assets/lootr/textures/entity/chest/normal.png");
    if (Files.exists(legacy) == Files.exists(modern))
      throw new IllegalStateException("Expected exactly one target-version ordinary chest texture");
    var path = Files.exists(legacy) ? legacy : modern;
    if (!Files.isRegularFile(path) || Files.isSymbolicLink(path))
      throw new IllegalStateException("Exported chest texture is not the expected owned file");
    var before = Files.readAllBytes(path);
    var image = javax.imageio.ImageIO.read(path.toFile());
    if (image == null || image.getWidth() != 64 || image.getHeight() != 64)
      throw new IllegalStateException("Unexpected chest UV layout");
    int changed = 0;
    for (int y = 35; y < 41; y++)
      for (int x = 17; x < 25; x++) {
        int pixel = image.getRGB(x, y);
        if ((pixel >>> 24) == 0) continue;
        image.setRGB(x, y, pixel & 0xff000000 | 0x00ff00b0);
        changed++;
      }
    if (changed == 0 || !javax.imageio.ImageIO.write(image, "PNG", path.toFile()))
      throw new IllegalStateException("Fixture marker was not written");
    result.addProperty("markerPixels", changed);
    result.addProperty("editedTexture", exported.relativize(path).toString());
    result.addProperty(
        "textureBeforeSha256", design.inherent.lootr_styled.resources.TextureImages.hash(before));
    result.addProperty(
        "textureAfterSha256",
        design.inherent.lootr_styled.resources.TextureImages.hash(Files.readAllBytes(path)));
  }

  private void markCopiedBarrel() throws Exception {
    var descriptor =
        JsonParser.parseString(Files.readString(exported.resolve("profile.json")))
            .getAsJsonObject();
    var bindings =
        descriptor.getAsJsonObject("models").entrySet().stream()
            .filter(entry -> entry.getKey().endsWith("barrel_unopened.json"))
            .toList();
    if (bindings.size() != 1)
      throw new IllegalStateException("Expected one exported unlooted closed barrel model");
    var modelId = ResourceId.parse(bindings.getFirst().getValue().getAsString());
    var modelFile = exported.resolve("assets").resolve(modelId.namespace()).resolve(modelId.path());
    if (!modelFile.normalize().startsWith(exported) || Files.isSymbolicLink(modelFile))
      throw new IllegalStateException("Exported model escaped its owned copy");
    var model = JsonParser.parseString(Files.readString(modelFile)).getAsJsonObject();
    var originalModel = model.deepCopy();
    var originalModelBytes = Files.readAllBytes(modelFile);
    var surface = ResourceId.parse(model.getAsJsonObject("textures").get("surface").getAsString());
    var originalTexture =
        exported
            .resolve("assets")
            .resolve(surface.namespace())
            .resolve("textures")
            .resolve(surface.path() + ".png");
    if (!originalTexture.normalize().startsWith(exported) || Files.isSymbolicLink(originalTexture))
      throw new IllegalStateException("Exported surface escaped its owned copy");
    var bytes = Files.readAllBytes(originalTexture);
    var image = javax.imageio.ImageIO.read(originalTexture.toFile());
    if (image == null) throw new IllegalStateException("The exported barrel surface is not a PNG");
    int changed = 0;
    for (int y = 0; y < image.getHeight(); y++)
      for (int x = 0; x < image.getWidth(); x++) {
        int pixel = image.getRGB(x, y);
        if ((pixel >>> 24) == 0) continue;
        image.setRGB(x, y, pixel & 0xff000000 | 0x0030ef80);
        changed++;
      }
    var texture = exported.resolve("assets/lootr_styled_export/textures/block/creator_barrel.png");
    Files.createDirectories(texture.getParent());
    if (changed == 0
        || Files.exists(texture)
        || !javax.imageio.ImageIO.write(image, "PNG", texture.toFile()))
      throw new IllegalStateException("The owned barrel surface was not written to a new path");
    model
        .getAsJsonObject("textures")
        .addProperty("surface", "lootr_styled_export:block/creator_barrel");
    Files.writeString(modelFile, model.toString() + "\n");
    var writtenModel = JsonParser.parseString(Files.readString(modelFile)).getAsJsonObject();
    if (!writtenModel
        .getAsJsonObject("textures")
        .get("surface")
        .getAsString()
        .equals("lootr_styled_export:block/creator_barrel"))
      throw new IllegalStateException("The copied model lost its edited surface binding");
    writtenModel
        .getAsJsonObject("textures")
        .add("surface", originalModel.getAsJsonObject("textures").get("surface"));
    if (!writtenModel.equals(originalModel))
      throw new IllegalStateException("The fixture changed geometry or an unrelated model binding");
    result.addProperty("modelOnlySurfaceChanged", true);
    result.addProperty(
        "modelBeforeSha256",
        design.inherent.lootr_styled.resources.TextureImages.hash(originalModelBytes));
    result.addProperty(
        "modelAfterSha256",
        design.inherent.lootr_styled.resources.TextureImages.hash(Files.readAllBytes(modelFile)));
    result.addProperty("editedModel", exported.relativize(modelFile).toString());
    result.addProperty("originalSurface", surface.toString());
    result.addProperty("editedTexture", exported.relativize(texture).toString());
    result.addProperty("markerPixels", changed);
    result.addProperty(
        "textureBeforeSha256", design.inherent.lootr_styled.resources.TextureImages.hash(bytes));
    result.addProperty(
        "textureAfterSha256",
        design.inherent.lootr_styled.resources.TextureImages.hash(Files.readAllBytes(texture)));
  }

  private AbstractWidget profileList() {
    return UiProbe.children(root).stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .filter(value -> value.getMessage().getString().equals("Available profiles"))
        .findFirst()
        .orElse(null);
  }

  private boolean comparisonReady(int paneCount) throws Exception {
    var field = ClientGraphicHost.class.getDeclaredField("views");
    field.setAccessible(true);
    var views = (java.util.Map<?, ?>) field.get(host);
    var visible =
        views.values().stream()
            .map(value -> (ClientGraphicHost.View<?, ?>) value)
            .filter(value -> value.snapshot().visible())
            .toList();
    var observation = new JsonObject();
    observation.addProperty("phase", phase.name());
    observation.addProperty("visibleViews", visible.size());
    result.add("lastComparison", observation);
    if (visible.size() != paneCount) return false;
    var graphics = new java.util.ArrayList<Object>();
    var prepared = new java.util.ArrayList<PreparedGraphic>();
    for (var view : visible) {
      var state = view.snapshot().state();
      if (state == ClientGraphicHost.State.REFUSED
          || state == ClientGraphicHost.State.FAILED
          || state == ClientGraphicHost.State.UNAVAILABLE)
        throw new IllegalStateException(
            "Creator audition is unavailable: " + view.snapshot(), view.failure().orElse(null));
      if (!(view.preparation().orElse(null) instanceof GraphicPreparation.Ready ready))
        return false;
      prepared.add(ready.graphic());
      Object graphic = read(ready.graphic(), "graphic");
      if (!(graphic instanceof ClientMeshGraphic))
        throw new IllegalStateException("Creator preview did not use the original mesh host");
      graphics.add(graphic);
    }
    observation.addProperty("panes", graphics.size());
    var facts = new JsonArray();
    for (var graphic : prepared)
      for (var fact : graphic.facts()) facts.add(fact.id() + "=" + fact.value());
    observation.add("facts", facts);
    if (!graphics.equals(observedContent)) {
      observedContent = List.copyOf(graphics);
      preparedScenes = new JsonArray();
      var scenes =
          new java.util.ArrayList<design.inherent.reform.presentation.graphics.GraphicScene>();
      for (var graphic : graphics) {
        var scene =
            (design.inherent.reform.presentation.graphics.GraphicScene)
                read(read(graphic, "nativeGraphic"), "scene");
        scenes.add(scene);
        var pane = new JsonObject();
        pane.addProperty("vertices", scene.mesh().vertices().size());
        pane.addProperty("triangles", scene.mesh().triangles().size());
        var textures = new JsonArray();
        for (var entry : scene.textures().entrySet()) {
          var pixels = entry.getValue();
          var texture = new JsonObject();
          texture.addProperty("id", entry.getKey().toString());
          texture.addProperty("width", pixels.width());
          texture.addProperty("height", pixels.height());
          int green = 0;
          var argb = pixels.argb();
          var bytes = java.nio.ByteBuffer.allocate(argb.length * 4);
          for (int pixel : argb) {
            if ((pixel >>> 24) != 0 && (pixel & 0xffffff) == 0x30ef80) green++;
            bytes.putInt(pixel);
          }
          texture.addProperty("greenMarkerPixels", green);
          texture.addProperty(
              "argbSha256",
              design.inherent.lootr_styled.resources.TextureImages.hash(bytes.array()));
          textures.add(texture);
        }
        pane.add("textures", textures);
        preparedScenes.add(pane);
      }
      if (scenes.size() == 2) {
        result.addProperty(
            "lastVerticesEqual",
            scenes.get(0).mesh().vertices().equals(scenes.get(1).mesh().vertices()));
        result.addProperty(
            "lastTrianglesEqual",
            scenes.get(0).mesh().triangles().equals(scenes.get(1).mesh().triangles()));
      }
    }
    observation.add("scenes", preparedScenes);
    return graphics.size() == paneCount;
  }

  private static Object read(Object object, String name) throws Exception {
    var field = object.getClass().getDeclaredField(name);
    field.setAccessible(true);
    return field.get(object);
  }

  private int markerPixels(int pane) {
    int count = 0;
    for (var texture : preparedScenes.get(pane).getAsJsonObject().getAsJsonArray("textures"))
      count += texture.getAsJsonObject().get("greenMarkerPixels").getAsInt();
    return count;
  }

  private void requirePreviewChoices(String models, String artwork) {
    var facts = result.getAsJsonObject("lastComparison").getAsJsonArray("facts");
    for (var expected :
        List.of(
            "lootr_styled:preview/models_effective=" + models,
            "lootr_styled:preview/artwork_effective=" + artwork)) {
      boolean present = false;
      for (var value : facts) if (value.getAsString().equals(expected)) present = true;
      if (!present)
        throw new IllegalStateException("Preview omitted its exact role choice: " + expected);
    }
  }

  private boolean image(Minecraft mc, String name) throws Exception {
    if (phase == Phase.PREVIEW || phase == Phase.APPLIED || phase == Phase.ARTWORK_ONLY) {
      String title =
          phase == Phase.APPLIED || preparedScenes.size() == 1
              ? "A: Current appearance"
              : "B: Selected appearance";
      var viewport =
          UiProbe.children(root).stream()
              .filter(AbstractWidget.class::isInstance)
              .map(AbstractWidget.class::cast)
              .filter(value -> value.getMessage().getString().equals(title))
              .findFirst()
              .orElse(null);
      if (viewport == null || !reveal(viewport)) return false;
      var composition = CompositionProbeAccess.current(host);
      if (composition == null || composition.camera().isEmpty()) return false;
      var field = ClientGraphicHost.class.getDeclaredField("views");
      field.setAccessible(true);
      var views = (java.util.Map<?, ?>) field.get(host);
      var role =
          title.startsWith("A:") ? PreviewBranch.Role.BASELINE : PreviewBranch.Role.CANDIDATE;
      var source =
          composition.state().snapshot().value().branches().stream()
              .filter(branch -> branch.role() == role)
              .findFirst()
              .orElseThrow()
              .stamp();
      var diagnostic = new JsonObject();
      diagnostic.addProperty("target", title);
      diagnostic.addProperty("camera", composition.camera().orElseThrow().toString());
      diagnostic.addProperty("x", viewport.getX());
      diagnostic.addProperty("y", viewport.getY());
      diagnostic.addProperty("width", viewport.getWidth());
      diagnostic.addProperty("height", viewport.getHeight());
      var draws = new JsonArray();
      diagnostic.add("draws", draws);
      result.add("imageReadiness", diagnostic);
      boolean targetDrawn = false;
      for (var raw : views.values()) {
        var view = (ClientGraphicHost.View<?, ?>) raw;
        if (!view.snapshot().visible()) continue;
        if (!(view.preparation().orElse(null) instanceof GraphicPreparation.Ready ready))
          return false;
        var graphic = read(ready.graphic(), "graphic");
        var rendered = read(read(graphic, "nativeGraphic"), "renderedCamera");
        var draw = new JsonObject();
        draw.addProperty("stamp", ready.graphic().stamp().toString());
        draw.addProperty("renderedCamera", String.valueOf(rendered));
        draws.add(draw);
        if (source.isPresent() && source.orElseThrow().equals(ready.graphic().stamp()))
          targetDrawn = composition.camera().orElseThrow().equals(rendered);
      }
      if (!targetDrawn) return false;
    }
    if (capture == null) capture = new FrameCapture(root);
    if (!capture.poll(mc, name)) return false;
    images.add(capture.receipt(name));
    return true;
  }

  private boolean reveal(AbstractWidget widget) throws Exception {
    var field = root.getClass().getDeclaredField("panel");
    field.setAccessible(true);
    var panel = (ScrollFrame) field.get(root);
    var top = ScrollFrame.class.getDeclaredField("top");
    var bottom = ScrollFrame.class.getDeclaredField("bottom");
    top.setAccessible(true);
    bottom.setAccessible(true);
    int a = top.getInt(panel), b = bottom.getInt(panel);
    int direction = widget.getY() < a + 2 ? 1 : widget.getY() + widget.getHeight() > b - 2 ? -1 : 0;
    if (direction == 0) return widget.active && widget.visible;
    panel.mouseScrolled(widget.getX() + widget.getWidth() / 2.0, (a + b) / 2.0, 0, direction);
    return false;
  }

  private void next(Phase value) {
    phase = value;
    capture = null;
  }

  JsonObject observations() {
    result.addProperty("phase", phase.name());
    return result.deepCopy();
  }
}
