package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.ClientRuntime;
import design.inherent.lootr_styled.client.NativeUi;
import design.inherent.lootr_styled.client.StylePreferences;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.edit.DraftLimits;
import design.inherent.reform.edit.DraftNode;
import design.inherent.reform.edit.DraftTree;
import design.inherent.reform.minecraft.client.ClientDestination;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientEditor;
import design.inherent.reform.minecraft.client.ClientGraphicHost;
import design.inherent.reform.presentation.DestinationId;
import design.inherent.reform.presentation.graphics.GraphicLimits;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/** Original owner, native edit/Save/reload actions, and rendered status footers. */
final class SavedStatusProbe {
  private static final FieldPath FRESH = FieldPath.ROOT.field("freshObjects");
  private final ClientEditingWorkflow workflow;
  private final ClientGraphicHost host;
  private final Screen root, parent;
  private final Path settings;
  private final byte[] original;
  private final ClientSettings expected;
  private final String initialFresh;
  private final DraftNode declaredDefaults;
  private final UUID generation;
  private final JsonObject result = new JsonObject();
  private final JsonArray captions = new JsonArray();
  private ClientEditor<ClientSettings> editor;
  private CompletableFuture<?> pending;
  private int phase, ticks;
  private FrameCapture capture;
  private UUID appliedGeneration;
  private long combinedFocusFrame = -1;
  private int combinedControlIdentity;
  private byte[] navigationSource;
  private DraftNode beforeDefaults;
  private DraftNode historyDraft;
  private UUID historyGeneration;
  private ClientDestination historyBackTarget, historyForwardTarget;

  SavedStatusProbe(Minecraft mc) throws Exception {
    result.addProperty("nativePid", ProcessHandle.current().pid());
    result.addProperty(
        "nativeStart", ProcessHandle.current().info().startInstant().orElseThrow().toString());
    parent = NativeUi.current();
    settings = ClientRuntime.configuration().root().resolve("settings.json");
    original = Files.readAllBytes(settings);
    var saved = ClientSettings.parse(original);
    initialFresh = saved.fresh().name();
    if (saved.fresh() != ClientSettings.DEFAULTS.fresh())
      throw new IllegalStateException(
          "Saved-status fixture needs the declared Fresh Objects default");
    declaredDefaults =
        DraftTree.from(
                StyleSettingsStore.DEFINITION.type(),
                ClientSettings.DEFAULTS,
                DraftLimits.CONFIGURATION)
            .root();
    expected =
        new ClientSettings(
            saved.enabled(),
            saved.models(),
            saved.artwork(),
            saved.fresh() == ClientSettings.Fresh.AUTO
                ? ClientSettings.Fresh.OFF
                : ClientSettings.Fresh.AUTO,
            saved.potTextures());
    generation = PreviewProbeAccess.generation(PreviewProbeAccess.activePack());
    workflow = StylePreferences.open(parent);
    host =
        workflow.graphics(new GraphicLimits(16L << 20, 32L << 20, 16L << 20, 256, 128L << 20), 2);
    root = workflow.screen();
    NativeUi.open(root);
    pending =
        WorkflowReveal.field(workflow, StyleSettingsStore.DEFINITION, FRESH)
            .thenAccept(value -> editor = value);
    result.add("captions", captions);
  }

  JsonObject tick(Minecraft mc) throws Exception {
    if (++ticks > 400) throw new IllegalStateException("Saved status timed out: " + observations());
    if (pending != null && !pending.isDone()) return null;
    if (pending != null) pending.join();
    if (editor != null && editor.isOpen() && !editor.form().controlReport().valid())
      throw new IllegalStateException(
          "The original custom controls failed: " + editor.form().controlReport(),
          editor.form().controlFailure().orElse(null));
    if (phase != 12
        && (NativeUi.current() != root || workflow.editor(StyleSettingsStore.DEFINITION) != editor))
      throw new IllegalStateException("Status actions replaced the original editor or screen");
    if (editor.busy()) return null;
    switch (phase) {
      case 0 -> {
        if (!editor.canSubmit() || editor.form().fieldControl(FRESH).isEmpty()) return null;
        var location =
            UiProbe.children(root).stream()
                .filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast)
                .filter(
                    widget -> widget.getClass().getName().endsWith("WorkspaceHeader$LocationText"))
                .map(widget -> widget.getMessage().getString())
                .toList();
        if (!location.contains("Fresh Objects")
            || location.stream()
                .anyMatch(label -> !java.util.Set.of("Home", "Fresh Objects").contains(label)))
          throw new IllegalStateException("Fresh Objects has the wrong location: " + location);
        var labels = new JsonArray();
        location.forEach(labels::add);
        result.add("integrationBreadcrumb", labels);
        result.addProperty("integrationLocationMatchesDestination", true);
        if (UiProbe.hasButton(root, "Inspect resources")
            || UiProbe.hasButton(root, "Export editable artwork"))
          throw new IllegalStateException("Integration contains another task's operations");
        for (var key : java.util.List.of("enabled", "models", "artwork", "potTextures"))
          if (editor.form().fieldControl(FieldPath.ROOT.field(key)).isPresent())
            throw new IllegalStateException(
                "Integration exposes a native appearance field: " + key);
        if (!editor.form().focusField(FRESH) || !NativeBindings.activateFocused(root))
          throw new IllegalStateException("Fresh Objects rejected native keyboard activation");
        next(1);
      }
      case 1 -> {
        if (!editor.view().dirty() || !hasCaption("Unsaved changes")) return null;
        if (!Arrays.equals(original, Files.readAllBytes(settings)))
          throw new IllegalStateException("Draft activation wrote settings");
        result.addProperty("dirtyDoesNotWrite", true);
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(15);
      }
      case 2 -> {
        hiddenFieldUnchangedSource();
        if (!UiProbe.hasButton(root, "Inspect resources")
            || UiProbe.hasButton(root, "Export editable artwork"))
          throw new IllegalStateException(
              "Native resource actions are grouped under the wrong task");
        if (!press("Save settings")) return null;
        next(3);
      }
      case 3 -> {
        if (editor.view().dirty()
            || !expected.equals(ClientSettings.parse(Files.readAllBytes(settings)))) return null;
        if (!generation.equals(PreviewProbeAccess.generation(PreviewProbeAccess.activePack())))
          throw new IllegalStateException("Save settings implicitly reloaded resources");
        result.addProperty("savedRevision", ClientRuntime.settingsStore().read().revision());
        result.addProperty("saveDoesNotApply", true);
        pending = WorkflowReveal.field(workflow, StyleSettingsStore.DEFINITION, FRESH);
        next(4);
      }
      case 4 -> {
        if (!hasCaption("Saved; reload needed")) return null;
        if (!image(mc, "status-saved")) return null;
        result.addProperty("savedReloadNeededVisible", true);
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(5);
      }
      case 5 -> {
        if (!press("Reload resources")) return null;
        next(6);
      }
      case 6 -> {
        var operation =
            workflow.operationInspection().flatMap(value -> value.observedOperation()).orElse(null);
        if (operation == null
            || !operation.operation().toString().equals("lootr_styled:reload")
            || !operation.terminal()) return null;
        if (generation.equals(PreviewProbeAccess.generation(PreviewProbeAccess.activePack())))
          throw new IllegalStateException("Reload resources did not replace its generation");
        if (!PreviewProbeAccess.settingsRevision()
            .equals(ClientRuntime.settingsStore().read().revision()))
          throw new IllegalStateException("Reload did not apply the saved source revision");
        result.addProperty("reloadOperationState", operation.state().name());
        pending = WorkflowReveal.field(workflow, StyleSettingsStore.DEFINITION, FRESH);
        next(7);
      }
      case 7 -> {
        if (editor.form().fieldControl(FRESH).isEmpty()) return null;
        if (hasCaption("Saved; reload needed")
            || hasCaption("Unsaved changes")
            || hasCaption("Reload not confirmed"))
          throw new IllegalStateException("Applied appearance retained a stale field status");
        if (!image(mc, "status-applied")) return null;
        result.addProperty("matchingAppliedRevisionQuiet", true);
        appliedGeneration = PreviewProbeAccess.generation(PreviewProbeAccess.activePack());
        if (!editor.form().focusField(FRESH) || !NativeBindings.activateFocused(root))
          throw new IllegalStateException("Fresh Objects rejected the second native edit");
        next(8);
      }
      case 8 -> {
        if (!editor.view().dirty()) return null;
        if (!expected.equals(ClientSettings.parse(Files.readAllBytes(settings)))
            || !appliedGeneration.equals(
                PreviewProbeAccess.generation(PreviewProbeAccess.activePack())))
          throw new IllegalStateException("The second draft edit saved or applied itself");
        result.addProperty("combinedDraftDoesNotWriteOrApply", true);
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(9);
      }
      case 9 -> {
        if (!UiProbe.hasButton(root, "Save and reload resources"))
          throw new IllegalStateException("The documented combined action is absent");
        var button = UiProbe.button(root, "Save and reload resources");
        if (combinedFocusFrame < 0) {
          if (!UiProbe.focusControl(root, button))
            throw new IllegalStateException("The combined action is not attached");
          combinedFocusFrame = FrameAudit.rootSequence(root);
          combinedControlIdentity = System.identityHashCode(button);
          return null;
        }
        if (FrameAudit.rootSequence(root) < combinedFocusFrame + 2) return null;
        var focus = new JsonObject();
        focus.addProperty("initialControlIdentity", combinedControlIdentity);
        focus.addProperty("currentControlIdentity", System.identityHashCode(button));
        focus.addProperty("active", button.active);
        focus.addProperty("focusedPath", UiProbe.focusedPath(root, button));
        focus.addProperty("windowActive", mc.isWindowActive());
        focus.addProperty("focused", button.isFocused());
        result.add("combinedFocus", focus);
        if (!button.active || !UiProbe.focusedPath(root, button))
          throw new IllegalStateException("The combined action lost native admission");
        NativeBindings.press(button);
        next(10);
      }
      case 10 -> {
        var operation =
            workflow.operationInspection().flatMap(value -> value.observedOperation()).orElse(null);
        if (operation == null
            || !operation.operation().toString().equals("lootr_styled:save_reload")
            || !operation.terminal()) return null;
        var facts = EffectProbeFacts.describe(operation);
        var source = ClientRuntime.settingsStore().read().revision();
        if (!facts.get("persistence").getAsString().equals("SAVED")
            || !facts.get("application").getAsString().equals("APPLIED")
            || !facts.get("summary").getAsString().equals("Settings saved; appearance reloaded")
            || !facts.get("savedRevision").getAsString().equals(source)
            || !facts.get("sourceRevision").getAsString().equals(source)
            || !source.equals(PreviewProbeAccess.settingsRevision())
            || appliedGeneration.equals(
                PreviewProbeAccess.generation(PreviewProbeAccess.activePack()))
            || !ClientSettings.parse(original)
                .equals(ClientSettings.parse(Files.readAllBytes(settings))))
          throw new IllegalStateException(
              "The combined action did not save and apply its own revision: " + facts);
        result.add("combinedSaveAndReload", facts);
        result.addProperty("combinedActionSavesAndAppliesExactRevision", true);
        pending = WorkflowReveal.field(workflow, StyleSettingsStore.DEFINITION, FRESH);
        next(11);
      }
      case 11 -> {
        if (editor.form().fieldControl(FRESH).isEmpty()) return null;
        if (hasCaption("Saved; reload needed")
            || hasCaption("Unsaved changes")
            || hasCaption("Reload not confirmed"))
          throw new IllegalStateException("Combined application retained a stale field status");
        if (!image(mc, "status-combined")) return null;
        result.addProperty("combinedAppliedRevisionQuiet", true);
        if (!editor.form().focusField(FRESH) || !NativeBindings.activateFocused(root))
          throw new IllegalStateException("Page history could not stage its original Fresh edit");
        next(33);
      }
      case 33 -> {
        if (!rawFresh().equals(expected.fresh().name())
            || !editor.view().dirty()
            || !editor.canSubmit()) return null;
        navigationSource = Files.readAllBytes(settings);
        historyBackTarget = workflow.navigation().current().orElseThrow();
        historyDraft = editor.view().snapshot().orElseThrow().draft().root();
        historyGeneration = PreviewProbeAccess.generation(PreviewProbeAccess.activePack());
        result.addProperty("pageHistoryDirtyDraft", true);
        pending =
            WorkflowReveal.view(
                workflow,
                StyleSettingsStore.DEFINITION,
                DestinationId.parse("lootr_styled:profiles_page"));
        next(13);
      }
      case 13 -> {
        if (!UiProbe.hasButton(root, "Try for Models")
            || !UiProbe.hasButton(root, "Try for Artwork")) return null;
        if (UiProbe.hasButton(root, "Inspect resources")
            || !UiProbe.hasButton(root, "Export editable artwork")
            || !UiProbe.hasButton(root, "Export barrel model")
            || workflow
                .componentFailure(DestinationId.parse("lootr_styled:profiles_page"))
                .isPresent())
          throw new IllegalStateException("Profiles lost its original controls or task grouping");
        if (!Arrays.equals(navigationSource, Files.readAllBytes(settings))
            || workflow.documents().size() != 1)
          throw new IllegalStateException("Profiles navigation wrote settings or added an owner");
        if (!image(mc, "status-profiles")) return null;
        result.addProperty("profilesKeepsOwnerAndTaskActions", true);
        historyUnchanged();
        historyForwardTarget = workflow.navigation().current().orElseThrow();
        result.addProperty("historyBackTarget", historyBackTarget.toString());
        result.addProperty("historyForwardTarget", historyForwardTarget.toString());
        next(29);
      }
      case 29 -> {
        if (!press("Back")) return null;
        next(30);
      }
      case 30 -> {
        if (!workflow.navigation().current().filter(historyBackTarget::equals).isPresent()
            || editor.form().fieldControl(FRESH).isEmpty()) return null;
        historyUnchanged();
        if (UiProbe.hasButton(root, "Try for Models"))
          throw new IllegalStateException("Back retained the Profiles page");
        result.addProperty("nativePageBack", true);
        next(31);
      }
      case 31 -> {
        if (!press("Forward")) return null;
        next(32);
      }
      case 32 -> {
        if (!workflow.navigation().current().filter(historyForwardTarget::equals).isPresent()
            || !UiProbe.hasButton(root, "Try for Models")) return null;
        historyUnchanged();
        if (editor.form().fieldControl(FRESH).isPresent())
          throw new IllegalStateException("Forward retained the Fresh Objects page");
        result.addProperty("nativePageForward", true);
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(14);
      }
      case 14 -> {
        if (!UiProbe.hasButton(root, "Inspect resources")) return null;
        if (workflow.editor(StyleSettingsStore.DEFINITION) != editor
            || !Arrays.equals(navigationSource, Files.readAllBytes(settings)))
          throw new IllegalStateException("Returning to Settings replaced its draft or source");
        result.addProperty("settingsInspectionRouteRestored", true);
        workflow.close();
        NativeUi.open(parent);
        next(12);
      }
      case 15 -> {
        hiddenFieldUnchangedSource();
        if (!press("Document actions…")) return null;
        next(16);
      }
      case 16 -> {
        if (!press("Undo")) return null;
        next(17);
      }
      case 17 -> {
        if (UiProbe.hasButton(root, "Undo") || !rawFresh().equals(initialFresh)) return null;
        hiddenFieldUnchangedSource();
        result.addProperty("hiddenFreshUndo", true);
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(18);
      }
      case 18 -> {
        if (!press("Document actions…")) return null;
        next(19);
      }
      case 19 -> {
        if (!press("Redo")) return null;
        next(20);
      }
      case 20 -> {
        if (UiProbe.hasButton(root, "Redo") || !rawFresh().equals(expected.fresh().name()))
          return null;
        hiddenFieldUnchangedSource();
        beforeDefaults = editor.view().snapshot().orElseThrow().draft().root();
        result.addProperty("hiddenFreshRedo", true);
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(21);
      }
      case 21 -> {
        if (!press("Document actions…")) return null;
        next(22);
      }
      case 22 -> {
        if (!press("Defaults")) return null;
        next(23);
      }
      case 23 -> {
        if (UiProbe.hasButton(root, "Defaults")
            || !editor.view().snapshot().orElseThrow().draft().root().equals(declaredDefaults))
          return null;
        hiddenFieldUnchangedSource();
        result.addProperty("hiddenFreshDefaults", true);
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(24);
      }
      case 24 -> {
        if (!press("Document actions…")) return null;
        next(25);
      }
      case 25 -> {
        if (!press("Undo")) return null;
        next(26);
      }
      case 26 -> {
        if (UiProbe.hasButton(root, "Undo")
            || !editor.view().snapshot().orElseThrow().draft().root().equals(beforeDefaults))
          return null;
        hiddenFieldUnchangedSource();
        if (!rawFresh().equals(expected.fresh().name()) || !editor.view().dirty())
          throw new IllegalStateException(
              "Defaults Undo did not restore the complete pending draft");
        result.addProperty("hiddenFreshDefaultsUndo", true);
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(27);
      }
      case 27 -> {
        hiddenFieldUnchangedSource();
        if (!press("Review changes…")) return null;
        next(28);
      }
      case 28 -> {
        var review = workflow.inspection().flatMap(value -> value.reviewedInput());
        if (review.isEmpty()) return null;
        var fresh =
            review.orElseThrow().entries().stream()
                .filter(entry -> entry.path().equals(FRESH))
                .findFirst()
                .orElseThrow(() ->
                    new IllegalStateException(
                        "Complete draft review omitted hidden Fresh Objects"));
        if (!com.google.gson.JsonParser.parseString(fresh.baseline())
                .getAsString()
                .equals(initialFresh)
            || !com.google.gson.JsonParser.parseString(fresh.draft())
                .getAsString()
                .equals(expected.fresh().name()))
          throw new IllegalStateException("Review lost the hidden field's real values");
        if (!Arrays.equals(original, Files.readAllBytes(settings))
            || !generation.equals(PreviewProbeAccess.generation(PreviewProbeAccess.activePack())))
          throw new IllegalStateException("Review saved or applied the pending draft");
        result.addProperty("hiddenFreshReview", true);
        result.addProperty("reviewedFreshBaseline", fresh.baseline());
        result.addProperty("reviewedFreshDraft", fresh.draft());
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(2);
      }
      case 12 -> {
        if (workflow.isOpen() || editor.isOpen() || NativeUi.current() != parent) return null;
        if (host.nativeOwnership().bytes() != 0
            || host.retainedInput().bytes() != 0
            || host.retainedOutput().bytes() != 0) return null;
        if (host.nativeOwnership().resources() != 0
            || host.retainedInput().resources() != 0
            || host.retainedOutput().resources() != 0
            || host.releaseFailureCount() != 0)
          throw new IllegalStateException("Saved-status workflow did not retire its graphics");
        result.addProperty("allFinalLedgersZero", true);
        result.addProperty("sameOwnerAndClosed", true);
        return result;
      }
      default -> throw new IllegalStateException("Unknown status phase");
    }
    return null;
  }

  private boolean hasCaption(String expectedCaption) {
    return UiProbe.children(root).stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .anyMatch(
            widget -> widget.visible && widget.getMessage().getString().equals(expectedCaption));
  }

  private String rawFresh() {
    return ((DraftNode.Scalar) editor.view().snapshot().orElseThrow().draft().at(FRESH)).raw();
  }

  private void hiddenFieldUnchangedSource() throws Exception {
    if (editor.form().fieldControl(FRESH).isPresent())
      throw new IllegalStateException(
          "Appearance still renders the integration's Fresh Objects field");
    if (!Arrays.equals(original, Files.readAllBytes(settings))
        || !generation.equals(PreviewProbeAccess.generation(PreviewProbeAccess.activePack())))
      throw new IllegalStateException("Navigation or document history saved or applied settings");
  }

  private void historyUnchanged() throws Exception {
    if (workflow.editor(StyleSettingsStore.DEFINITION) != editor
        || workflow.documents().size() != 1
        || !editor.view().dirty()
        || !historyDraft.equals(editor.view().snapshot().orElseThrow().draft().root())
        || !Arrays.equals(navigationSource, Files.readAllBytes(settings))
        || !historyGeneration.equals(
            PreviewProbeAccess.generation(PreviewProbeAccess.activePack())))
      throw new IllegalStateException(
          "Page history changed its owner, draft, source, or resources");
  }

  private boolean press(String caption) {
    if (!UiProbe.hasButton(root, caption) || !UiProbe.button(root, caption).active) return false;
    NativeBindings.press(UiProbe.button(root, caption));
    return true;
  }

  private boolean image(Minecraft mc, String name) throws Exception {
    if (capture == null) capture = new FrameCapture(root);
    if (!capture.poll(mc, name)) return false;
    captions.add(name);
    capture = null;
    return true;
  }

  JsonObject observations() {
    result.addProperty("phase", phase);
    var labels = new JsonArray();
    UiProbe.children(root).stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .filter(widget -> widget.visible)
        .forEach(widget -> labels.add(widget.getMessage().getString()));
    result.add("visibleLabels", labels);
    return result;
  }

  private void next(int value) {
    phase = value;
    ticks = 0;
  }
}
