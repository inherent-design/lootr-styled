package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientEditor;
import design.inherent.reform.presentation.graphics.GraphicCamera;
import java.lang.ref.WeakReference;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Native camera commands and redraws on the same prepared domain graphic and actual owner. */
final class SemanticCameraProbe {
  private final Screen root;
  private final ClientEditingWorkflow workflow;
  private final ClientEditor<ClientSettings> editor;
  private final ClientSettings draft;
  private final String location;
  private final GraphicCamera original;
  private final BooleanSupplier reveal;
  private final int preparations;
  private final JsonArray rows = new JsonArray();
  private GraphicCamera expected;
  private WeakReference<design.inherent.reform.minecraft.client.ClientMeshGraphic> graphic;
  private FrameCapture capture;
  private JsonObject resetCapture;
  private long baseline;
  private int step, phase;
  private String rootReading = "", viewportReading = "";
  private JsonObject activation;
  private long focusDraw;

  SemanticCameraProbe(
      Screen root,
      ClientEditingWorkflow workflow,
      String location,
      GraphicCamera original,
      BooleanSupplier reveal) {
    this.root = root;
    this.workflow = workflow;
    this.location = location;
    this.original = original;
    this.reveal = reveal;
    editor = workflow.editor(StyleSettingsStore.DEFINITION);
    draft = candidate();
    preparations = SemanticProfileAudit.count();
    SemanticCameraAudit.begin();
  }

  String location() {
    return location;
  }

  boolean tick(Minecraft mc) throws Exception {
    require(workflow.editor(StyleSettingsStore.DEFINITION) == editor, "Camera changed editor");
    require(candidate().equals(draft), "Camera changed the complete draft");
    require(SemanticProfileAudit.count() == preparations, "Camera prepared another scene");
    if (phase == 3) return true;
    if (phase == 2) {
      if (!capture.poll(mc, "semantic-camera-" + location + "-reset")) return false;
      resetCapture = capture.receipt("semantic-camera-" + location + "-reset");
      step++;
      phase = 0;
    }
    if (phase == 0) {
      String action = action();
      var button = UiProbe.button(root, action);
      rootReading = root.getNarrationMessage().getString();
      var viewport =
          UiProbe.children(root).stream()
              .filter(net.minecraft.client.gui.components.AbstractWidget.class::isInstance)
              .map(net.minecraft.client.gui.components.AbstractWidget.class::cast)
              .filter(
                  w ->
                      w.getMessage()
                          .getString()
                          .equals(
                              location.equals("appearance")
                                  ? "Appearance preview"
                                  : "Profile preview"))
              .findFirst()
              .orElseThrow();
      viewportReading = NativeBindings.narration(viewport);
      if (!button.active || !viewportReading.contains("Preview ready.")) return false;
      var before = GraphicDrawAudit.lastRendered();
      graphic = before.graphic();
      baseline = before.sequence();
      expected =
          switch (step) {
            case 0 ->
                new GraphicCamera(
                    original.yaw(),
                    original.pitch(),
                    original.zoom() * 1.2,
                    original.panX(),
                    original.panY());
            case 1, 3 -> original;
            case 2 -> GraphicCamera.STANDARD;
            default -> throw new IllegalStateException("Unknown camera step");
          };
      require(
          UiProbe.focusControl(root, button) && UiProbe.focusedPath(root, button),
          "Camera command has no current native focus");
      activation = new JsonObject();
      activation.addProperty("action", action);
      activation.addProperty("buttonIdentity", System.identityHashCode(button));
      activation.addProperty("x", button.getX());
      activation.addProperty("y", button.getY());
      activation.addProperty("width", button.getWidth());
      activation.addProperty("height", button.getHeight());
      activation.addProperty("narration", NativeBindings.narration(button));
      activation.addProperty("drawBefore", GraphicDrawAudit.lastRendered().sequence());
      activation.addProperty("attachedAfterFocus", UiProbe.children(root).contains(button));
      focusDraw = FrameAudit.rootSequence(root);
      phase = 4;
      return false;
    }
    if (phase == 4) {
      if (FrameAudit.rootSequence(root) <= focusDraw) return false;
      var button = UiProbe.button(root, action());
      if (!button.active || !UiProbe.focusedPath(root, button)) return false;
      activation.addProperty("presentedButtonIdentity", System.identityHashCode(button));
      activation.addProperty("focusRootDraw", focusDraw);
      activation.addProperty("activationRootDraw", FrameAudit.rootSequence(root));
      require(NativeBindings.activateFocused(root), "Native camera command refused " + action());
      activation.addProperty("stillAttached", UiProbe.children(root).contains(button));
      activation.addProperty("stillFocused", UiProbe.focusedPath(root, button));
      activation.add("publicCallsAfterKey", SemanticCameraAudit.report());
      phase = 1;
    }
    if (!reveal.getAsBoolean()) return false;
    var sample = GraphicDrawAudit.lastRendered();
    if (sample.sequence() <= baseline || !sample.camera().equals(expected)) return false;
    require(
        graphic.get() != null && sample.graphic().get() == graphic.get(),
        "Camera command replaced its prepared graphic");
    var row = new JsonObject();
    row.addProperty("action", action());
    row.addProperty("camera", sample.camera().toString());
    row.addProperty("baselineDraw", baseline);
    row.addProperty("draw", sample.sequence());
    row.addProperty("sameGraphic", true);
    row.addProperty("preparations", preparations);
    row.addProperty("rootReadingBefore", rootReading);
    row.addProperty("viewportReadingBefore", viewportReading);
    row.add("activation", activation);
    rows.add(row);
    if (step == 2) {
      capture = new FrameCapture(root);
      phase = 2;
    } else if (++step == 4) {
      require(sample.camera().equals(original), "Camera did not restore the edited view");
      phase = 3;
    } else phase = 0;
    return phase == 3;
  }

  private String action() {
    return switch (step) {
      case 0 -> "Zoom in";
      case 1 -> "Zoom out";
      case 2 -> "Reset view";
      case 3 -> location.equals("appearance") ? "Rotate left" : "Rotate right";
      default -> throw new IllegalStateException("Unknown camera action");
    };
  }

  private ClientSettings candidate() {
    return editor.view().snapshot().orElseThrow().inspect().candidate().orElseThrow().value();
  }

  JsonObject report() {
    var value = new JsonObject();
    value.addProperty("location", location);
    value.addProperty("complete", phase == 3);
    value.addProperty("phase", phase);
    value.addProperty("step", step);
    value.addProperty("rootReading", rootReading);
    value.addProperty("viewportReading", viewportReading);
    value.addProperty("actualCamera", GraphicDrawAudit.lastRendered().camera().toString());
    value.addProperty("baselineDraw", baseline);
    value.addProperty("lastDraw", GraphicDrawAudit.lastRendered().sequence());
    value.add("resetCall", SemanticCameraAudit.report());
    if (activation != null) value.add("activation", activation);
    value.addProperty("expectedCamera", expected == null ? "not offered" : expected.toString());
    value.addProperty("preparations", preparations);
    value.addProperty("originalCamera", original.toString());
    value.add("steps", rows);
    if (resetCapture != null) value.add("resetCapture", resetCapture);
    return value;
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
