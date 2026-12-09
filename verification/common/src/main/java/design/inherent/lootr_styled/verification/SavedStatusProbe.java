package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.ClientRuntime;
import design.inherent.lootr_styled.client.NativeUi;
import design.inherent.lootr_styled.client.StylePreferences;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientEditor;
import design.inherent.reform.minecraft.client.ClientGraphicHost;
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
  private final UUID generation;
  private final JsonObject result = new JsonObject();
  private final JsonArray captions = new JsonArray();
  private ClientEditor<ClientSettings> editor;
  private CompletableFuture<?> pending;
  private int phase, ticks;
  private FrameCapture capture;
  private UUID appliedGeneration;
  private long combinedFocusFrame = -1;

  SavedStatusProbe(Minecraft mc) throws Exception {
    parent = NativeUi.current();
    settings = ClientRuntime.configuration().root().resolve("settings.json");
    original = Files.readAllBytes(settings);
    var saved = ClientSettings.parse(original);
    expected =
        new ClientSettings(
            saved.enabled(),
            saved.models(),
            saved.artwork(),
            saved.fresh() == ClientSettings.Fresh.AUTO
                ? ClientSettings.Fresh.OFF
                : ClientSettings.Fresh.AUTO);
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
    if (phase < 12
        && (NativeUi.current() != root || workflow.editor(StyleSettingsStore.DEFINITION) != editor))
      throw new IllegalStateException("Status actions replaced the original editor or screen");
    if (editor.busy()) return null;
    switch (phase) {
      case 0 -> {
        if (!editor.canSubmit() || editor.form().fieldControl(FRESH).isEmpty()) return null;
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
        next(2);
      }
      case 2 -> {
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
          return null;
        }
        if (FrameAudit.rootSequence(root) < combinedFocusFrame + 2) return null;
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
        workflow.close();
        NativeUi.open(parent);
        next(12);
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
