package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.ClientRuntime;
import design.inherent.lootr_styled.client.NativeUi;
import design.inherent.lootr_styled.client.StylePreferences;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.edit.DraftEdit;
import design.inherent.reform.edit.DraftRevision;
import design.inherent.reform.minecraft.client.*;
import design.inherent.reform.minecraft.client.ui.UiReadingContent;
import design.inherent.reform.operation.DocumentActions;
import design.inherent.reform.operation.OperationDescriptor.EntryPoint;
import design.inherent.reform.presentation.graphics.GraphicCamera;
import design.inherent.reform.presentation.graphics.GraphicLimits;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Automatic A, meaningful B, shared camera, original-owner Undo, and actual host retirement. */
final class SemanticComparisonProbe {
  private enum Phase {
    CURRENT,
    SHIFT_INPUT,
    SHIFT_RELEASE,
    PAGE_SCROLL,
    SUBJECT_CHEST,
    SUBJECT_LID,
    SUBJECT_FRACTION,
    SUBJECT_BARREL,
    SUBJECT_RESTORED,
    SELECTED,
    ROTATED,
    NARROW,
    RETURNED,
    HELP_LIST,
    RESTORED,
    CLOSED
  }

  private final ClientEditingWorkflow workflow;
  private final ClientGraphicHost host;
  private final Screen parent, root;
  private final Path settings;
  private final byte[] original;
  private final UUID generation;
  private final CompletableFuture<?> admission;
  private ClientEditor<ClientSettings> editor;
  private CompletableFuture<?> pending;
  private Phase phase = Phase.CURRENT;
  private FrameCapture capture;
  private GraphicCamera beforeRotation;
  private GraphicCamera layoutCamera;
  private DraftRevision layoutRevision;
  private final int[] originalWindow;
  private final int originalWidth, originalHeight;
  private long layoutPreparations, layoutReads, layoutDiscoveries;
  private int ticks;
  private int subjectNavigation;
  private GraphicCamera inputCamera;
  private int scrollY;
  private long inputPreparations, inputReads, inputDiscoveries, inputDraw;
  private final JsonObject result = new JsonObject();
  private final JsonArray frames = new JsonArray();
  private final JsonArray layouts = new JsonArray();
  private final JsonArray narration = new JsonArray();
  private final JsonArray textLayouts = new JsonArray();

  SemanticComparisonProbe(Minecraft mc) throws Exception {
    parent = NativeUi.current();
    originalWindow = NativeBindings.windowSize(mc);
    settings = ClientRuntime.configuration().root().resolve("settings.json");
    original = Files.readAllBytes(settings);
    if (!ClientSettings.parse(original).models().equals(ClientSettings.DEFAULTS.models()))
      throw new IllegalStateException("Comparison fixture requires the ordinary applied default");
    generation = PreviewProbeAccess.generation(PreviewProbeAccess.activePack());
    workflow = StylePreferences.open(parent);
    root = workflow.screen();
    NativeUi.open(root);
    originalWidth = root.width;
    originalHeight = root.height;
    host =
        workflow.graphics(new GraphicLimits(16L << 20, 32L << 20, 16L << 20, 256, 128L << 20), 1);
    admission =
        WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION)
            .thenAccept(value -> editor = value);
    result.add("frames", frames);
    result.add("layouts", layouts);
    result.add("narration", narration);
    result.add("textLayouts", textLayouts);
    result.addProperty(
        "inputScope",
        "Original-owner edit/Undo and native button callback; no physical pointer claim");
  }

  JsonObject tick(Minecraft mc) throws Exception {
    if (++ticks > 500)
      throw new IllegalStateException("Comparison timed out: " + phase + ": " + result);
    if (!admission.isDone()) return null;
    admission.join();
    if (pending != null && !pending.isDone()) return null;
    if (pending != null) pending.join();
    if (!Arrays.equals(original, Files.readAllBytes(settings))
        || !generation.equals(PreviewProbeAccess.generation(PreviewProbeAccess.activePack())))
      throw new IllegalStateException(
          "Preview or Undo changed saved settings or applied resources");
    if (phase != Phase.CLOSED
        && (NativeUi.current() != root || workflow.editor(StyleSettingsStore.DEFINITION) != editor))
      throw new IllegalStateException("Comparison replaced its original editor/root");
    switch (phase) {
      case CURRENT -> {
        if (!mc.isWindowActive() || !NativeBindings.unobscured(mc)) return null;
        var view = ready(1);
        if (view == null || !image(mc, "comparison-current")) return null;
        var viewport = viewport();
        if (NativeBindings.hasTooltip(viewport))
          throw new IllegalStateException("Preview retains the duplicate navigation tooltip");
        var help = ClientGraphicHost.navigationHelp().getString();
        if (help.lines().count() < 4 || help.contains(";"))
          throw new IllegalStateException("Preview navigation help is not a readable list");
        var camera = view.camera();
        if (viewport.mouseScrolled(
                viewport.getX() + viewport.getWidth() / 2.0,
                viewport.getY() + viewport.getHeight() / 2.0,
                0,
                1)
            || !camera.equals(view.camera()))
          throw new IllegalStateException(
              "Ordinary wheel input was consumed or zoomed the preview");
        result.addProperty("duplicateNavigationTooltipRemoved", true);
        result.addProperty("ordinaryWheelUnconsumedAndCameraUnchanged", true);
        result.addProperty("navigationHelpList", help);
        result.addProperty("automaticCurrentWithoutPrepare", true);
        result.addProperty("equalSelectedHidden", true);
        requireReuse(view, true);
        result.addProperty("equalInputsReusePreparedScene", true);
        requireControl("Barrel open", true);
        requireControl("Lid position", false);
        inputPreparations = UiCostAudit.preparations();
        inputReads = UiCostAudit.settingsReads();
        inputDiscoveries = UiCostAudit.discoveries();
        verifyDrag(view, false);
        Files.writeString(shiftMarker(mc), "hold");
        next(Phase.SHIFT_INPUT);
      }
      case SHIFT_INPUT -> {
        boolean held = NativeBindings.shiftDown();
        result.addProperty("shiftInputWindowActive", mc.isWindowActive());
        result.addProperty("shiftInputNativeHeld", held);
        if (!held) return null;
        var view = ready(1);
        if (view == null) return null;
        verifyDrag(view, true);
        var before = view.camera();
        double[] box = raster();
        if (!root.mouseScrolled(box[0], box[1], 0, .5))
          throw new IllegalStateException("Shift-wheel did not reach the original viewport");
        near(view.camera().zoom(), before.zoom() * Math.sqrt(1.2));
        near(view.camera().yaw(), before.yaw());
        near(view.camera().pitch(), before.pitch());
        result.addProperty("nativeShiftWheelZoom", true);
        Files.writeString(shiftMarker(mc), "release");
        next(Phase.SHIFT_RELEASE);
      }
      case SHIFT_RELEASE -> {
        if (NativeBindings.shiftDown()) return null;
        var view = ready(1);
        if (view == null) return null;
        inputCamera = view.camera();
        scrollY = viewport().getY();
        inputDraw = FrameAudit.rootSequence(root);
        double[] box = raster();
        if (!root.mouseScrolled(box[0], box[1], 0, -1))
          throw new IllegalStateException("Ordinary wheel did not reach the surrounding page");
        next(Phase.PAGE_SCROLL);
      }
      case PAGE_SCROLL -> {
        if (FrameAudit.rootSequence(root) < inputDraw + 2) return null;
        var view = ready(1);
        if (view == null) return null;
        if (!inputCamera.equals(view.camera()) || viewport().getY() >= scrollY)
          throw new IllegalStateException("Ordinary wheel zoomed or failed to scroll the page");
        if (inputPreparations != UiCostAudit.preparations()
            || inputReads != UiCostAudit.settingsReads()
            || inputDiscoveries != UiCostAudit.discoveries())
          throw new IllegalStateException(
              "Camera input re-prepared or re-read the resource source");
        result.addProperty("ordinaryWheelScrollsPageWithoutZoom", true);
        result.addProperty("cameraInputDoesNotPrepareOrRead", true);
        Files.deleteIfExists(shiftMarker(mc));
        next(Phase.SUBJECT_CHEST);
      }
      case SUBJECT_CHEST -> {
        if (!chooseContainer(1)) return null;
        next(Phase.SUBJECT_LID);
      }
      case SUBJECT_LID -> {
        var view = ready(1);
        if (view == null || !subject(view).get("container").getAsString().equals("CHEST"))
          return null;
        requireControl("Barrel open", false);
        requireControl("Lid position", true);
        var input =
            UiProbe.children(root).stream()
                .filter(EditBox.class::isInstance)
                .map(EditBox.class::cast)
                .filter(value -> value.getMessage().getString().equals("Lid position"))
                .findFirst()
                .orElseThrow();
        if (!UiProbe.focusControl(root, input))
          throw new IllegalStateException("Lid position did not receive native focus");
        input.setValue("0.37125");
        if (!NativeBindings.key(root, "key.keyboard.enter"))
          throw new IllegalStateException("Lid position refused exact text submission");
        next(Phase.SUBJECT_FRACTION);
      }
      case SUBJECT_FRACTION -> {
        var view = ready(1);
        if (view == null || subject(view).get("lid").getAsFloat() != .37125f) return null;
        if (!image(mc, "comparison-subject-fraction")) return null;
        result.add("fractionalChestSubject", subject(view));
        subjectNavigation = 0;
        next(Phase.SUBJECT_BARREL);
      }
      case SUBJECT_BARREL -> {
        if (!chooseContainer(0)) return null;
        next(Phase.SUBJECT_RESTORED);
      }
      case SUBJECT_RESTORED -> {
        var view = ready(1);
        if (view == null || !subject(view).get("container").getAsString().equals("BARREL"))
          return null;
        requireControl("Barrel open", true);
        requireControl("Lid position", false);
        if (subject(view).get("lid").getAsFloat() != .37125f)
          throw new IllegalStateException("Changing containers lost the exact chest pose");
        result.addProperty("nativeConditionalPoseControlsAndRememberedFraction", true);
        var path = FieldPath.ROOT.field("models");
        var snapshot = editor.view().snapshot().orElseThrow();
        pending =
            DocumentActions.result(
                    editor
                        .actions()
                        .edit(
                            EntryPoint.GUI,
                            new DraftEdit(
                                snapshot.target(path),
                                new DraftEdit.SetRaw(ClientSettings.VANILLA.toString()))))
                .toCompletableFuture();
        next(Phase.SELECTED);
      }
      case SELECTED -> {
        var view = ready(2);
        if (view == null || !image(mc, "comparison-selected")) return null;
        result.addProperty("changedSelectionShowsTwoPanes", true);
        requireReuse(view, false);
        result.addProperty("changedInputsCannotClaimReuse", true);
        beforeRotation = view.camera();
        var button = UiProbe.button(root, "Rotate right");
        if (!button.active) throw new IllegalStateException("Rotate right is disabled");
        NativeBindings.press(button);
        next(Phase.ROTATED);
      }
      case ROTATED -> {
        var view = ready(2);
        if (view == null || beforeRotation.equals(view.camera())) return null;
        for (var graphic : panes(view)) {
          var nativeGraphic = field(graphic, "nativeGraphic");
          if (!view.camera().equals(field(nativeGraphic, "renderedCamera"))) return null;
        }
        if (!image(mc, "comparison-rotated")) return null;
        result.addProperty("bothRenderedWithSharedEditedCamera", true);
        layoutCamera = view.camera();
        layoutRevision = DraftRevision.of(editor.view().snapshot().orElseThrow());
        layoutPreparations = UiCostAudit.preparations();
        layoutReads = UiCostAudit.settingsReads();
        layoutDiscoveries = UiCostAudit.discoveries();
        NativeBindings.resizeWindow(mc, 640, 640);
        next(Phase.NARROW);
      }
      case NARROW -> {
        if (!Arrays.equals(NativeBindings.windowSize(mc), new int[] {640, 640})
            || root.width == originalWidth && root.height == originalHeight) return null;
        var view = ready(2);
        if (view == null || !image(mc, "comparison-stacked")) return null;
        layout(view, true);
        result.addProperty("stackedAtNarrowWindow", true);
        NativeBindings.resizeWindow(mc, originalWindow[0], originalWindow[1]);
        next(Phase.RETURNED);
      }
      case RETURNED -> {
        if (!Arrays.equals(NativeBindings.windowSize(mc), originalWindow)
            || root.width != originalWidth
            || root.height != originalHeight) return null;
        var view = ready(2);
        if (view == null || !image(mc, "comparison-returned")) return null;
        layout(view, false);
        result.addProperty("sideBySideRestored", true);
        result.addProperty("reflowRetainsDraftCameraAndFrozenInputs", true);
        next(Phase.HELP_LIST);
      }
      case HELP_LIST -> {
        var button = UiProbe.button(root, "Reset view");
        if (!UiProbe.focusControl(root, button))
          throw new IllegalStateException("Camera action did not receive native focus");
        if (capture == null) capture = new FrameCapture(root);
        if (!capture.poll(mc, "comparison-navigation-list")) return null;
        frames.add(capture.receipt("comparison-navigation-list"));
        capture = null;
        result.addProperty("navigationListCaptured", true);
        pending =
            DocumentActions.result(editor.actions().undo(EntryPoint.GUI)).toCompletableFuture();
        next(Phase.RESTORED);
      }
      case RESTORED -> {
        var view = ready(1);
        if (view == null || !image(mc, "comparison-restored")) return null;
        requireReuse(view, true);
        result.addProperty("undoRestoresInputReuse", true);
        result.addProperty("originalOwnerUndoHidesB", true);
        result.addProperty("sourceAndAppliedGenerationUnchanged", true);
        workflow.close();
        NativeUi.open(parent);
        next(Phase.CLOSED);
      }
      case CLOSED -> {
        if (host.retainedInput().bytes() != 0
            || host.retainedOutput().bytes() != 0
            || host.nativeOwnership().bytes() != 0
            || host.retainedInput().resources() != 0
            || host.retainedOutput().resources() != 0
            || host.nativeOwnership().resources() != 0) return null;
        if (host.releaseFailureCount() != 0)
          throw new IllegalStateException("Comparison release failed");
        result.addProperty("allFinalLedgersZero", true);
        result.addProperty("peakNativeBytes", host.nativeOwnership().peakBytes());
        result.addProperty("peakOutputBytes", host.retainedOutput().peakBytes());
        result.addProperty("peakNativeResources", host.nativeOwnership().peakResources());
        result.addProperty("complete", true);
        return result;
      }
    }
    return null;
  }

  private boolean chooseContainer(int index) {
    var list =
        UiProbe.children(root).stream()
            .filter(AbstractWidget.class::isInstance)
            .map(AbstractWidget.class::cast)
            .filter(value -> value.getMessage().getString().equals("Container"))
            .findFirst()
            .orElseThrow();
    if (!UiProbe.focusControl(root, list))
      throw new IllegalStateException("Container did not receive native focus");
    var key =
        subjectNavigation == 0
            ? "key.keyboard.home"
            : subjectNavigation <= index ? "key.keyboard.down" : "key.keyboard.enter";
    if (!NativeBindings.key(root, key)) throw new IllegalStateException("Container refused " + key);
    return subjectNavigation++ > index;
  }

  private static Path shiftMarker(Minecraft mc) {
    return mc.gameDirectory.toPath().resolve(".lootr-styled-review-shift");
  }

  private double[] raster() throws Exception {
    var widget = viewport();
    var navigation = field(widget, "navigation");
    var supplier = (java.util.function.Supplier<?>) field(navigation, "raster");
    var image = (design.inherent.reform.presentation.graphics.GraphicRasterViewport) supplier.get();
    if (image == null || image.width() <= 0 || image.height() <= 0)
      throw new IllegalStateException("Viewport has no admitted raster");
    return new double[] {
      widget.getX() + image.x() + image.width() / 2.0,
      widget.getY() + image.y() + image.height() / 2.0,
      image.width(),
      image.height()
    };
  }

  private void verifyDrag(ClientGraphicHost.View<?, ?> view, boolean shift) throws Exception {
    if (NativeBindings.shiftDown() != shift)
      throw new IllegalStateException("Native Shift state differs from the selected case");
    var before = view.camera();
    double[] box = raster();
    if (!NativeBindings.pointerDown(root, box[0], box[1])
        || !NativeBindings.pointerDrag(root, box[0] + 12, box[1] + 6, 12, 6)
        || !NativeBindings.pointerUp(root, box[0] + 12, box[1] + 6))
      throw new IllegalStateException("Original viewport refused the native drag sequence");
    var after = view.camera();
    if (shift) {
      near(after.panX(), before.panX() + 24.0 / box[2]);
      near(after.panY(), before.panY() - 12.0 / box[3]);
      near(after.yaw(), before.yaw());
      near(after.pitch(), before.pitch());
    } else {
      near(after.yaw(), before.yaw() + 12.0 * 360 / box[3]);
      near(after.pitch(), Math.clamp(before.pitch() + 6.0 * 360 / box[3], -89, 89));
      near(after.panX(), before.panX());
      near(after.panY(), before.panY());
    }
    near(after.zoom(), before.zoom());
    result.addProperty(shift ? "nativeShiftDragPans" : "nativePlainDragOrbits", true);
  }

  private static void near(double actual, double expected) {
    if (Math.abs(actual - expected) > 1e-7)
      throw new IllegalStateException("Camera mismatch: " + actual + " != " + expected);
  }

  private void requireControl(String label, boolean expected) {
    boolean present =
        UiProbe.children(root).stream()
            .filter(AbstractWidget.class::isInstance)
            .map(AbstractWidget.class::cast)
            .anyMatch(value -> value.visible && value.getMessage().getString().startsWith(label));
    if (present != expected)
      throw new IllegalStateException("Unexpected conditional control: " + label + ": " + present);
  }

  private JsonObject subject(ClientGraphicHost.View<?, ?> view) throws Exception {
    return new com.google.gson.Gson()
        .toJsonTree(field(field(view, "latest"), "subject"))
        .getAsJsonObject();
  }

  private ClientGraphicHost.View<?, ?> ready(int expected) throws Exception {
    @SuppressWarnings("unchecked")
    var views = (Map<UUID, ClientGraphicHost.View<?, ?>>) field(host, "views");
    if (views.size() != 1) return null;
    var view = views.values().iterator().next();
    var state = view.snapshot().state();
    result.addProperty("lastState", state.toString());
    result.addProperty("lastReport", view.snapshot().report().toString());
    if (state == ClientGraphicHost.State.FAILED
        || state == ClientGraphicHost.State.REFUSED
        || state == ClientGraphicHost.State.UNAVAILABLE)
      throw new IllegalStateException(
          "Comparison unavailable: " + view.snapshot(), view.failure().orElse(null));
    if (state != ClientGraphicHost.State.READY
        || !(view.preparation().orElse(null) instanceof GraphicPreparation.Ready)) return null;
    return panes(view).size() == expected ? view : null;
  }

  private List<?> panes(ClientGraphicHost.View<?, ?> view) throws Exception {
    var prepared = (GraphicPreparation.Ready) view.preparation().orElseThrow();
    return (List<?>) field(field(field(prepared.graphic(), "graphic"), "content"), "graphics");
  }

  private void layout(ClientGraphicHost.View<?, ?> view, boolean stacked) throws Exception {
    if (!layoutCamera.equals(view.camera())
        || !layoutRevision.equals(DraftRevision.of(editor.view().snapshot().orElseThrow())))
      throw new IllegalStateException("Comparison reflow changed its camera or original draft");
    if (layoutPreparations != UiCostAudit.preparations()
        || layoutReads != UiCostAudit.settingsReads()
        || layoutDiscoveries != UiCostAudit.discoveries())
      throw new IllegalStateException("Comparison reflow re-read or re-prepared its domain inputs");
    var prepared = (GraphicPreparation.Ready) view.preparation().orElseThrow();
    var content = field(field(prepared.graphic(), "graphic"), "content");
    var widgets = (List<?>) field(content, "widgets");
    var a = (AbstractWidget) widgets.get(0);
    var b = (AbstractWidget) widgets.get(1);
    if (stacked
        ? a.getX() != b.getX() || b.getY() < a.getY() + a.getHeight()
        : a.getY() != b.getY() || b.getX() < a.getX() + a.getWidth())
      throw new IllegalStateException(
          "Comparison panes did not use the intended non-overlapping layout");
    if (a.getWidth() < 140 || b.getWidth() < 140 || a.getHeight() < 64 || b.getHeight() < 64)
      throw new IllegalStateException(
          "Comparison panes fell below their supported drawable extent");
    var row = new JsonObject();
    row.addProperty("stacked", stacked);
    row.addProperty("screenWidth", root.width);
    row.addProperty("screenHeight", root.height);
    row.addProperty("preparations", layoutPreparations);
    row.addProperty("settingsReads", layoutReads);
    row.addProperty("discoveries", layoutDiscoveries);
    var boxes = new JsonArray();
    for (var widget : List.of(a, b)) {
      var box = new JsonObject();
      box.addProperty("x", widget.getX());
      box.addProperty("y", widget.getY());
      box.addProperty("width", widget.getWidth());
      box.addProperty("height", widget.getHeight());
      boxes.add(box);
    }
    row.add("panes", boxes);
    layouts.add(row);
  }

  private boolean image(Minecraft mc, String name) throws Exception {
    var widget = viewport();
    if (widget == null) return false;
    UiProbe.focusControl(root, widget);
    var panel =
        UiProbe.children(root).stream()
            .filter(ScrollFrame.class::isInstance)
            .map(ScrollFrame.class::cast)
            .filter(value -> value.children().contains(widget))
            .findFirst()
            .orElseThrow();
    double x = widget.getX() + widget.getWidth() / 2.0;
    if (!panel.isMouseOver(x, widget.getY() + widget.getHeight() / 2.0)) {
      panel.mouseScrolled(x, root.height / 2.0, 0, -4);
      return false;
    }
    var view =
        ready(
            phase == Phase.CURRENT || phase == Phase.RESTORED || phase == Phase.SUBJECT_FRACTION
                ? 1
                : 2);
    if (view == null) return false;
    for (var graphic : panes(view))
      if (!view.camera().equals(field(field(graphic, "nativeGraphic"), "renderedCamera")))
        return false;
    if (capture == null) capture = new FrameCapture(root);
    if (!capture.poll(mc, name)) return false;
    frames.add(capture.receipt(name));
    var spoken = new JsonObject();
    spoken.addProperty("frame", name);
    spoken.addProperty("host", NativeBindings.narration(widget));
    var facts = new JsonArray();
    for (var fact : view.facts()) {
      var item = new JsonObject();
      item.addProperty("title", fact.title());
      item.addProperty("value", fact.value());
      facts.add(item);
    }
    spoken.add("facts", facts);
    var inputs = new JsonArray();
    for (var graphic : panes(view)) {
      var nativeGraphic = field(graphic, "nativeGraphic");
      var scene =
          (design.inherent.reform.presentation.graphics.GraphicScene) field(nativeGraphic, "scene");
      var input = new JsonObject();
      input.addProperty("graphicIdentity", System.identityHashCode(graphic));
      input.addProperty("nativeIdentity", System.identityHashCode(nativeGraphic));
      input.addProperty("vertices", scene.mesh().vertices().size());
      input.addProperty("triangles", scene.mesh().triangles().size());
      input.addProperty("geometrySha256", IsolatedGraphicProbe.geometryHash(scene));
      input.addProperty("textureSha256", IsolatedGraphicProbe.textureHash(scene));
      inputs.add(input);
    }
    spoken.add("sceneInputs", inputs);
    narration.add(spoken);
    textLayouts.add(textLayout(mc, panel, name));
    return true;
  }

  private AbstractWidget viewport() {
    return UiProbe.children(root).stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .filter(value -> value.getMessage().getString().equals("Appearance preview"))
        .findFirst()
        .orElse(null);
  }

  private static void requireReuse(ClientGraphicHost.View<?, ?> view, boolean expected) {
    var fact =
        view.facts().stream()
            .filter(
                value -> value.id().toString().equals("lootr_styled:preview/current_scene_reused"))
            .findFirst()
            .orElseThrow();
    var message =
        expected
            ? "Current and selected inputs match exactly; one scene is prepared"
            : "Inputs differ; prepared appearances are compared";
    if (!fact.value().equals(message))
      throw new IllegalStateException("The comparison reported the wrong effective-input reuse");
  }

  /** Passive committed-row witness; never changes a disclosure, layout, or control. */
  private static JsonObject textLayout(Minecraft mc, ScrollFrame panel, String name)
      throws Exception {
    var result = new JsonObject();
    result.addProperty("frame", name);
    result.addProperty("panelIdentity", System.identityHashCode(panel));
    var rows = new JsonArray();
    for (var at : (List<?>) field(panel, "layout")) {
      var row = field(at, "row");
      var label = (net.minecraft.network.chat.Component) field(row, "label");
      var summary = (net.minecraft.network.chat.Component) field(row, "summary");
      if (label.getString().isEmpty() && summary.getString().isEmpty()) continue;
      var item = new JsonObject();
      item.addProperty("key", (String) field(row, "key"));
      item.addProperty("label", label.getString());
      item.addProperty("summary", summary.getString());
      for (var coordinate : List.of("x", "y", "width", "height", "textWidth", "textY", "summaryY"))
        item.addProperty(coordinate, (Number) field(at, coordinate));
      int width = (Integer) field(at, "textWidth");
      item.addProperty("labelLines", mc.font.split(label, width).size());
      item.addProperty("summaryLines", mc.font.split(summary, width).size());
      rows.add(item);
    }
    result.add("rows", rows);
    var supplier = (java.util.function.Supplier<?>) field(panel, "readingContent");
    var reading = (UiReadingContent) supplier.get();
    result.addProperty("readingNarration", reading.narrationMessage().getString());
    return result;
  }

  private void next(Phase next) {
    phase = next;
    capture = null;
  }

  JsonObject report() {
    result.addProperty("phase", phase.name());
    return result.deepCopy();
  }

  private static Object field(Object owner, String name) throws Exception {
    for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
      try {
        var field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
      } catch (NoSuchFieldException absent) {
        /* The field may belong to the native superclass. */
      }
    }
    throw new NoSuchFieldException(owner.getClass().getName() + "." + name);
  }
}
