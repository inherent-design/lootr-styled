package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.minecraft.client.ClientDestination;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientEditor;
import design.inherent.reform.presentation.DestinationId;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

/** Real workspace history before any domain preparation; no private host inspection. */
final class SemanticHeaderProbe {
  private static final ClientDestination PROFILES =
      new ClientDestination.View(DestinationId.parse("lootr_styled:profiles_page"));
  private final Screen root;
  private final ClientEditingWorkflow workflow;
  private final ClientEditor<ClientSettings> editor;
  private final ClientSettings draft;
  private final ClientDestination initial;
  private final JsonArray observations = new JsonArray();
  private final JsonArray captures = new JsonArray();
  private final JsonArray retiredCallbacks = new JsonArray();
  private final JsonArray keyEvents = new JsonArray();
  private final JsonArray homeEvents = new JsonArray();
  private CompletableFuture<?> pending;
  private AbstractButton stale;
  private FrameCapture capture;
  private int phase, tabs;

  SemanticHeaderProbe(
      Screen root, ClientEditingWorkflow workflow, ClientEditor<ClientSettings> editor) {
    this.root = root;
    this.workflow = workflow;
    this.editor = editor;
    draft = editor.view().snapshot().orElseThrow().inspect().candidate().orElseThrow().value();
    initial = workflow.navigation().current().orElseThrow();
  }

  boolean tick(Minecraft mc) throws Exception {
    if (workflow.editor(StyleSettingsStore.DEFINITION) != editor
        || SemanticProfileAudit.count() != 0
        || !draft.equals(
            editor.view().snapshot().orElseThrow().inspect().candidate().orElseThrow().value()))
      throw new IllegalStateException(
          "Header history changed the editor/draft or prepared a scene");
    switch (phase) {
      case 0 -> {
        record("appearance", true, false);
        capture = new FrameCapture(root);
        phase = 1;
      }
      case 1 -> {
        if (!capture.poll(mc, "semantic-header-appearance")) return false;
        captures.add(capture.receipt("semantic-header-appearance"));
        stale = history("Back");
        pointer(stale);
        phase = 2;
      }
      case 2 -> {
        if (!current(new ClientDestination.Home())) return false;
        record("home-after-back", false, true);
        retired("Back");
        phase = 3;
      }
      case 3 -> {
        if (!current(new ClientDestination.Home()))
          throw new IllegalStateException("A retired Back callback navigated");
        if (!keyboardForward()) return false;
        phase = 4;
      }
      case 4 -> {
        if (!current(initial)) return false;
        record("appearance-after-forward", true, false);
        pending =
            WorkflowReveal.view(
                workflow,
                StyleSettingsStore.DEFINITION,
                DestinationId.parse("lootr_styled:profiles_page"));
        phase = 5;
      }
      case 5 -> {
        if (!pending.isDone()) return false;
        pending.join();
        if (!current(PROFILES)) throw new IllegalStateException("Wrong revealed Profiles target");
        record("profiles", true, false);
        retired("Forward");
        phase = 6;
      }
      case 6 -> {
        if (!current(PROFILES))
          throw new IllegalStateException("A retired Forward callback navigated");
        capture = new FrameCapture(root);
        phase = 7;
      }
      case 7 -> {
        if (!capture.poll(mc, "semantic-header-profiles")) return false;
        captures.add(capture.receipt("semantic-header-profiles"));
        stale = history("Back");
        pointer(stale);
        phase = 8;
      }
      case 8 -> {
        if (!current(initial)) return false;
        record("appearance-before-second-forward", true, true);
        retired("Back");
        phase = 9;
      }
      case 9 -> {
        if (!current(initial))
          throw new IllegalStateException("A retired Back traversed available current history");
        if (!keyboardForward()) return false;
        phase = 10;
      }
      case 10 -> {
        if (!current(PROFILES)) return false;
        record("profiles-after-forward", true, false);
        pointer(history("Back"));
        phase = 11;
      }
      case 11 -> {
        if (!current(initial)) return false;
        record("appearance-restored", true, true);
        retired("Forward");
        phase = 12;
      }
      case 12 -> {
        if (!current(initial))
          throw new IllegalStateException("A retired Forward traversed available current history");
        phase = 13;
      }
      case 13 -> {
        stale = sidebarHome();
        var row = new JsonObject();
        row.addProperty("event", "sidebar-home-press");
        row.addProperty("x", stale.getX());
        row.addProperty("y", stale.getY());
        row.addProperty("width", stale.getWidth());
        row.addProperty("height", stale.getHeight());
        row.addProperty("headerX", history("Back").getX());
        row.addProperty("headerBottom", history("Back").getY() + history("Back").getHeight());
        row.addProperty("narration", NativeBindings.narration(stale));
        pointer(stale);
        row.addProperty("handled", true);
        homeEvents.add(row);
        phase = 14;
      }
      case 14 -> {
        if (!current(new ClientDestination.Home())) return false;
        record("home-after-sidebar", true, false);
        pointer(history("Back"));
        phase = 15;
      }
      case 15 -> {
        if (!current(initial)) return false;
        record("appearance-after-home-back", true, true);
        retired("Home");
        phase = 16;
      }
      case 16 -> {
        if (!current(initial)) throw new IllegalStateException("A retired Home callback navigated");
        var row = new JsonObject();
        row.addProperty("event", "retired-home-refused");
        row.addProperty("sameEditor", workflow.editor(StyleSettingsStore.DEFINITION) == editor);
        row.addProperty("preparations", SemanticProfileAudit.count());
        homeEvents.add(row);
        phase = 17;
      }
      case 17 -> {
        return true;
      }
      default -> throw new IllegalStateException("Unknown header phase");
    }
    return false;
  }

  private boolean current(ClientDestination target) {
    return workflow.navigation().current().filter(target::equals).isPresent();
  }

  private AbstractButton history(String label) {
    return UiProbe.children(root).stream()
        .filter(AbstractButton.class::isInstance)
        .map(AbstractButton.class::cast)
        .filter(button -> button.getMessage().getString().equals(label))
        .min(java.util.Comparator.comparingInt(AbstractButton::getY))
        .orElseThrow(() -> new IllegalStateException("Missing history control: " + label));
  }

  private AbstractButton sidebarHome() {
    var back = history("Back");
    // The native sidebar is left of and below the header; its Home is not a breadcrumb.
    return UiProbe.children(root).stream()
        .filter(AbstractButton.class::isInstance)
        .map(AbstractButton.class::cast)
        .filter(button -> button.visible && button.active)
        .filter(button -> button.getMessage().getString().equals("Home"))
        .filter(button -> button.getX() < back.getX())
        .filter(button -> button.getY() >= back.getY() + back.getHeight())
        .min(java.util.Comparator.comparingInt(AbstractButton::getX))
        .orElseThrow(() -> new IllegalStateException("Missing persistent Home sidebar entry"));
  }

  private void record(String location, boolean back, boolean forward) {
    var row = new JsonObject();
    row.addProperty("location", location);
    row.addProperty("destination", workflow.navigation().current().orElseThrow().toString());
    var controls = new JsonArray();
    for (var label : java.util.List.of("Back", "Forward")) {
      var button = history(label);
      boolean expected = label.equals("Back") ? back : forward;
      if (!button.visible || button.active != expected)
        throw new IllegalStateException(
            "Incorrect history availability: " + label + ": " + location);
      var control = new JsonObject();
      control.addProperty("label", label);
      control.addProperty("narration", NativeBindings.narration(button));
      control.addProperty("x", button.getX());
      control.addProperty("y", button.getY());
      control.addProperty("width", button.getWidth());
      control.addProperty("height", button.getHeight());
      control.addProperty("active", button.active);
      controls.add(control);
    }
    row.add("controls", controls);
    observations.add(row);
  }

  private void pointer(AbstractButton button) {
    if (!button.active) throw new IllegalStateException("History action is disabled");
    double x = button.getX() + button.getWidth() / 2.0;
    double y = button.getY() + button.getHeight() / 2.0;
    if (!NativeBindings.pointerDown(root, x, y))
      throw new IllegalStateException("History pointer press was not handled");
    NativeBindings.pointerUp(root, x, y);
  }

  private boolean keyboardForward() {
    var button = history("Forward");
    GuiEventListener leaf = root;
    while (leaf instanceof ContainerEventHandler parent && parent.getFocused() != null)
      leaf = parent.getFocused();
    if (leaf == button) {
      if (!button.active || !NativeBindings.narration(button).contains("Forward"))
        throw new IllegalStateException("Focused Forward is unavailable or unnamed");
      stale = button;
      var event = keyEvent("space", button);
      boolean handled = NativeBindings.activateFocused(root);
      finishKey(event, handled);
      if (!handled) throw new IllegalStateException("Focused history key was not handled");
      return true;
    }
    if (++tabs > 256) throw new IllegalStateException("Tab did not reach Forward: " + report());
    var event = keyEvent("tab", button);
    finishKey(event, NativeBindings.key(root, "key.keyboard.tab"));
    return false;
  }

  private JsonObject keyEvent(String key, AbstractButton target) {
    var row = new JsonObject();
    row.addProperty("key", key);
    row.addProperty("phase", phase);
    row.addProperty("tabEvents", tabs);
    row.addProperty("target", System.identityHashCode(target));
    row.addProperty("targetFocused", target.isFocused());
    row.add("before", focusPath());
    return row;
  }

  private void finishKey(JsonObject event, boolean handled) {
    event.addProperty("handled", handled);
    event.addProperty("currentForward", System.identityHashCode(history("Forward")));
    event.add("after", focusPath());
    keyEvents.add(event);
    if (keyEvents.size() > 40) keyEvents.remove(8);
  }

  private JsonArray focusPath() {
    var path = new JsonArray();
    GuiEventListener child = root;
    for (int depth = 0; child != null && depth < 8; depth++) {
      var row = new JsonObject();
      row.addProperty("class", child.getClass().getName());
      row.addProperty("identity", System.identityHashCode(child));
      if (child instanceof AbstractWidget widget) {
        var message = widget.getMessage().getString();
        row.addProperty("label", message.substring(0, Math.min(message.length(), 120)));
        row.addProperty("active", widget.active);
        row.addProperty("visible", widget.visible);
        row.addProperty("focused", widget.isFocused());
      }
      path.add(row);
      child = child instanceof ContainerEventHandler parent ? parent.getFocused() : null;
    }
    return path;
  }

  private void retired(String label) {
    var row = new JsonObject();
    row.addProperty("label", label);
    row.addProperty("active", stale.active);
    row.addProperty("attached", UiProbe.children(root).stream().anyMatch(child -> child == stale));
    if (row.get("attached").getAsBoolean())
      throw new IllegalStateException("Retired history control is still attached");
    NativeBindings.press(stale);
    retiredCallbacks.add(row);
  }

  JsonObject report() {
    var result = new JsonObject();
    result.addProperty("phase", phase);
    result.addProperty("complete", phase == 17);
    result.addProperty("tabEvents", tabs);
    result.add("observations", observations);
    result.add("captures", captures);
    result.add("retiredCallbacks", retiredCallbacks);
    result.add("keyEvents", keyEvents);
    result.add("homeEvents", homeEvents);
    return result;
  }
}
