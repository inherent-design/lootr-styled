package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientEditor;
import design.inherent.reform.minecraft.client.ScrollFrame;
import design.inherent.reform.presentation.graphics.GraphicCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

/**
 * Actual Tab traversal; never installs a focus path or scrolls to substitute for keyboard reveal.
 */
final class SemanticKeyboardProbe {
  private final Screen root;
  private final ClientEditingWorkflow workflow;
  private final ClientEditor<ClientSettings> editor;
  private final ClientSettings draft;
  private final GraphicCamera camera;
  private final String location;
  private final int preparations;
  private final JsonArray keys = new JsonArray();
  private final JsonArray visibleCorners = new JsonArray();
  private FrameCapture capture;
  private JsonObject captured;
  private String narration = "";
  private int phase, visits;
  private boolean leftViewport;

  SemanticKeyboardProbe(
      Screen root, ClientEditingWorkflow workflow, String location, GraphicCamera camera) {
    this.root = root;
    this.workflow = workflow;
    this.location = location;
    this.camera = camera;
    editor = workflow.editor(StyleSettingsStore.DEFINITION);
    draft = editor.view().snapshot().orElseThrow().inspect().candidate().orElseThrow().value();
    preparations = SemanticProfileAudit.count();
  }

  String location() {
    return location;
  }

  boolean tick(Minecraft mc) throws Exception {
    require(workflow.editor(StyleSettingsStore.DEFINITION) == editor, "Keyboard replaced editor");
    require(
        editor
            .view()
            .snapshot()
            .orElseThrow()
            .inspect()
            .candidate()
            .orElseThrow()
            .value()
            .equals(draft),
        "Keyboard changed the complete draft");
    require(SemanticProfileAudit.count() == preparations, "Tab navigation prepared a scene");
    require(
        GraphicDrawAudit.lastRendered().camera().equals(camera), "Tab changed the preview camera");
    var viewport =
        UiProbe.children(root).stream()
            .filter(AbstractWidget.class::isInstance)
            .map(AbstractWidget.class::cast)
            .filter(w -> w.getMessage().getString().equals(previewTitle()))
            .findFirst()
            .orElseThrow();
    if (phase == 1) {
      require(UiProbe.focusedPath(root, viewport), "Keyboard preview focus did not persist");
      if (!capture.poll(mc, "semantic-keyboard-" + location)) return false;
      captured = capture.receipt("semantic-keyboard-" + location);
      narration = NativeBindings.narration(viewport);
      require(
          narration.contains(previewTitle())
              && narration.toLowerCase(java.util.Locale.ROOT).contains("ready")
              && narration.contains("Read-only preview"),
          "Focused preview narration lost title, state or read-only meaning: " + narration);
      var panel =
          UiProbe.children(root).stream()
              .filter(ScrollFrame.class::isInstance)
              .map(ScrollFrame.class::cast)
              .filter(p -> p.children().contains(viewport))
              .findFirst()
              .orElseThrow();
      for (int x : new int[] {viewport.getX() + 1, viewport.getRight() - 1})
        for (int y : new int[] {viewport.getY() + 1, viewport.getBottom() - 1}) {
          boolean shown = panel.isMouseOver(x, y);
          visibleCorners.add(shown);
          require(shown, "Tab focus leaves the preview outside its pane");
        }
      phase = 2;
    }
    if (phase == 3) return true;
    require(keys.size() < 160, "Tab did not reach the preview twice: " + report());
    var before = leaf(root);
    boolean handled = NativeBindings.key(root, "key.keyboard.tab");
    var after = leaf(root);
    var key = new JsonObject();
    key.addProperty("handled", handled);
    key.addProperty("focusChanged", before != after);
    key.addProperty("viewport", UiProbe.focusedPath(root, viewport));
    key.addProperty("label", after instanceof AbstractWidget w ? w.getMessage().getString() : "");
    key.addProperty("type", after == null ? "none" : after.getClass().getName());
    keys.add(key);
    require(before != after, "Native Tab did not move focus: " + report());
    if (phase == 2 && !UiProbe.focusedPath(root, viewport)) leftViewport = true;
    if (UiProbe.focusedPath(root, viewport)) {
      visits++;
      if (visits == 1) {
        capture = new FrameCapture(root);
        phase = 1;
      } else {
        require(leftViewport, "Native Tab did not leave the preview before returning");
        phase = 3;
      }
    }
    return phase == 3;
  }

  private static GuiEventListener leaf(ContainerEventHandler parent) {
    GuiEventListener at = parent.getFocused();
    for (int depth = 0; depth < 32 && at instanceof ContainerEventHandler nested; depth++) {
      var child = nested.getFocused();
      if (child == null) return at;
      at = child;
    }
    return at;
  }

  private String previewTitle() {
    return location.equals("appearance") ? "Appearance preview" : "Profile preview";
  }

  JsonObject report() {
    var result = new JsonObject();
    result.addProperty("location", location);
    result.addProperty("complete", phase == 3);
    result.addProperty("phase", phase);
    result.addProperty("visits", visits);
    result.addProperty("leftViewport", leftViewport);
    result.addProperty("preparations", preparations);
    result.addProperty("narration", narration);
    result.add("keys", keys);
    result.add("visibleCorners", visibleCorners);
    if (captured != null) result.add("capture", captured);
    return result;
  }

  private static void require(boolean condition, String reason) {
    if (!condition) throw new IllegalStateException(reason);
  }
}
