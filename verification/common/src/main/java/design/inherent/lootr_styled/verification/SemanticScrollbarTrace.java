package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.NativeUi;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ScrollFrame;
import design.inherent.reform.presentation.DestinationId;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.Comparator;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Opt-in, read-only private-state observations around actual root scrollbar input. */
final class SemanticScrollbarTrace {
  private final Screen root;
  private final ClientEditingWorkflow workflow;
  private final JsonArray observations = new JsonArray();
  private final JsonArray cases = new JsonArray();
  private final JsonArray setupControls = new JsonArray();
  private int phase;
  private int caseIndex;
  private int settling;
  private ScrollFrame captured;
  private double x;
  private double y;
  private double initialScroll;
  private double delta;
  private CompletableFuture<?> pending;

  static boolean enabled(Minecraft mc) {
    return Files.isRegularFile(mc.gameDirectory.toPath().resolve(".lootr-styled-scrollbar-trace"));
  }

  SemanticScrollbarTrace(Screen root, ClientEditingWorkflow workflow) {
    this.root = root;
    this.workflow = workflow;
    ScrollInputAudit.begin(root);
  }

  boolean tick(Minecraft mc) throws ReflectiveOperationException {
    if (NativeUi.current() != root)
      throw new IllegalStateException("Scrollbar trace lost original root");
    switch (phase) {
      case 0 -> {
        if (++settling < 3) return false;
        captured = target();
        if (callNumber(captured, "maximumScroll") <= 0)
          throw new IllegalStateException("Scrollbar case has no overflowing presented panel");
        initialScroll = number(captured, "scrollDistance").doubleValue();
        delta = initialScroll > callNumber(captured, "maximumScroll") / 2 ? -24 : 24;
        x = number(captured, "right").doubleValue() - 3;
        y = callNumber(captured, "thumbTop") + callNumber(captured, "thumbHeight") / 2;
        sample("before-press", null);
        boolean handled = NativeBindings.pointerDown(root, x, y);
        sample("after-press", handled);
        phase = 1;
      }
      case 1 -> {
        sample("next-tick-before-first-drag", null);
        boolean handled = NativeBindings.pointerDrag(root, x, y + delta, 0, delta);
        sample("after-first-drag", handled);
        phase = 2;
      }
      case 2 -> {
        sample("next-tick-before-second-drag", null);
        boolean handled = NativeBindings.pointerDrag(root, x, y + 2 * delta, 0, delta);
        sample("after-second-drag", handled);
        phase = 3;
      }
      case 3 -> {
        sample("next-tick-before-release", null);
        NativeBindings.pointerUp(root, x, y + 2 * delta);
        sample("after-release", null);
        var result = new JsonObject();
        result.addProperty("case", name());
        result.addProperty("initialScroll", initialScroll);
        result.addProperty("capturedPanelFinalScroll", number(captured, "scrollDistance"));
        result.addProperty("currentTargetFinalScroll", number(target(), "scrollDistance"));
        result.addProperty("currentTargetSame", target() == captured);
        cases.add(result);
        // Restore through the original native wheel path after capture has ended.
        var panel = target();
        root.mouseScrolled(
            number(panel, "right").doubleValue() - 3,
            number(panel, "top").doubleValue() + 5,
            0,
            100);
        if (caseIndex % 2 == 0) {
          for (var child : UiProbe.children(root)) {
            if (child instanceof EditBox box) {
              var record = new JsonObject();
              record.addProperty("case", name());
              record.addProperty("identity", identity(box));
              record.addProperty("label", box.getMessage().getString());
              record.addProperty("active", box.active);
              record.addProperty("visible", box.visible);
              record.addProperty("x", box.getX());
              record.addProperty("y", box.getY());
              record.addProperty("width", box.getWidth());
              setupControls.add(record);
            }
          }
          sample("before-query-focus-setup", null);
          var query =
              UiProbe.children(root).stream()
                  .filter(EditBox.class::isInstance)
                  .map(EditBox.class::cast)
                  .filter(
                      b ->
                          b.active
                              && b.visible
                              && b.getMessage().getString().equals("Search profiles"))
                  .min(Comparator.comparingInt(AbstractWidget::getY))
                  .orElseThrow(
                      () ->
                          new IllegalStateException(
                              "No visible existing query for focused control"));
          if (!UiProbe.focusControl(root, query))
            throw new IllegalStateException("Existing query is not attached to original root");
          double qx = query.getX() + query.getWidth() / 2.0;
          double qy = query.getY() + query.getHeight() / 2.0;
          NativeBindings.pointerDown(root, qx, qy);
          NativeBindings.pointerUp(root, qx, qy);
          caseIndex++;
          settling = 0;
          phase = 0;
        } else if (caseIndex == 1) {
          var info =
              UiProbe.children(root).stream()
                  .filter(AbstractButton.class::isInstance)
                  .map(AbstractButton.class::cast)
                  .filter(b -> b.getClass().getSimpleName().equals("InformationButton"))
                  .filter(b -> b.active && b.visible)
                  .min(Comparator.comparingInt(AbstractWidget::getY))
                  .orElseThrow(
                      () -> new IllegalStateException("No visible original information action"));
          pointer(info);
          phase = 4;
        } else if (caseIndex == 3) {
          var close =
              UiProbe.children(root).stream()
                  .filter(AbstractButton.class::isInstance)
                  .map(AbstractButton.class::cast)
                  .filter(
                      b ->
                          b.active
                              && b.visible
                              && b.getMessage().getString().equals("Close information"))
                  .findFirst()
                  .orElseThrow();
          pointer(close);
          phase = 5;
        } else {
          pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
          phase = 7;
        }
      }
      case 4 -> {
        if (!informationOpen()) return false;
        caseIndex = 2;
        settling = 0;
        phase = 0;
      }
      case 5 -> {
        if (informationOpen()) return false;
        pending =
            WorkflowReveal.view(
                workflow,
                StyleSettingsStore.DEFINITION,
                DestinationId.parse("lootr_styled:profiles_page"));
        phase = 6;
      }
      case 6 -> {
        if (!pending.isDone()) return false;
        pending.join();
        caseIndex = 4;
        settling = 0;
        phase = 0;
      }
      case 7 -> {
        if (!pending.isDone()) return false;
        pending.join();
        phase = 8;
      }
      case 8 -> {
        ScrollInputAudit.end();
        return true;
      }
      default -> throw new IllegalStateException("Unknown scrollbar trace phase");
    }
    return false;
  }

  private String name() {
    return switch (caseIndex) {
      case 0 -> "settings-information-off-natural-focus";
      case 1 -> "settings-information-off-query-focus";
      case 2 -> "settings-information-on-natural-focus";
      case 3 -> "settings-information-on-query-focus";
      case 4 -> "profiles-information-off-natural-focus";
      default -> "profiles-information-off-query-focus";
    };
  }

  private ScrollFrame target() throws ReflectiveOperationException {
    var primary = read(root, "panel");
    if (primary instanceof ScrollFrame frame && callNumber(frame, "maximumScroll") > 0)
      return frame;
    return UiProbe.children(root).stream()
        .filter(ScrollFrame.class::isInstance)
        .map(ScrollFrame.class::cast)
        .filter(frame -> callNumberUnchecked(frame, "maximumScroll") > 0)
        .max(Comparator.comparingDouble(frame -> numberUnchecked(frame, "height")))
        .orElseGet(
            () -> {
              if (primary instanceof ScrollFrame frame) return frame;
              throw new IllegalStateException("No current original form panel");
            });
  }

  private void sample(String event, Boolean handled) throws ReflectiveOperationException {
    var row = new JsonObject();
    row.addProperty("case", name());
    row.addProperty("deltaY", delta);
    row.addProperty("event", event);
    row.addProperty("rootClass", root.getClass().getName());
    row.addProperty("root", System.identityHashCode(root));
    row.addProperty("rootDragging", root.isDragging());
    row.addProperty("rootFocused", identity(root.getFocused()));
    row.addProperty("panel", identity(read(root, "panel")));
    row.addProperty("informationPanel", identity(read(root, "informationPanel")));
    row.addProperty("informationOpen", informationOpen());
    row.addProperty("rebuildRequested", (Boolean) read(root, "rebuildRequested"));
    row.addProperty("ticking", (Boolean) read(root, "ticking"));
    row.addProperty("pointerDispatches", number(root, "pointerDispatches"));
    row.add("captured", panel(captured));
    row.add("currentTarget", panel(target()));
    if (handled != null) row.addProperty("eventHandled", handled);
    observations.add(row);
    var path = Minecraft.getInstance().gameDirectory.toPath().resolve("scrollbar-trace.json");
    try {
      Files.writeString(path, report().toString());
    } catch (java.io.IOException error) {
      throw new IllegalStateException(error);
    }
  }

  private static JsonObject panel(ScrollFrame panel) throws ReflectiveOperationException {
    var row = new JsonObject();
    row.addProperty("identity", identity(panel));
    row.addProperty("class", panel.getClass().getName());
    row.addProperty("dragging", panel.isDragging());
    row.addProperty("focused", identity(panel.getFocused()));
    row.addProperty(
        "focusedClass",
        panel.getFocused() == null ? "none" : panel.getFocused().getClass().getName());
    row.addProperty("thumbDragging", (Boolean) read(panel, "thumbDragging"));
    for (String field :
        new String[] {"left", "top", "right", "bottom", "height", "width", "scrollDistance"})
      row.addProperty(field, number(panel, field));
    row.addProperty("maximumScroll", callNumber(panel, "maximumScroll"));
    row.addProperty("thumbTop", callNumber(panel, "thumbTop"));
    row.addProperty("thumbHeight", callNumber(panel, "thumbHeight"));
    return row;
  }

  private void pointer(AbstractButton button) {
    if (!UiProbe.focusControl(root, button))
      throw new IllegalStateException("Original information action is not attached");
    double px = button.getX() + button.getWidth() / 2.0;
    double py = button.getY() + button.getHeight() / 2.0;
    NativeBindings.pointerDown(root, px, py);
    NativeBindings.pointerUp(root, px, py);
  }

  private boolean informationOpen() throws ReflectiveOperationException {
    Object information = read(root, "information");
    Method method = information.getClass().getDeclaredMethod("open");
    method.setAccessible(true);
    return (Boolean) method.invoke(information);
  }

  private static int identity(Object value) {
    return value == null ? 0 : System.identityHashCode(value);
  }

  private static Object read(Object object, String name) throws ReflectiveOperationException {
    for (Class<?> type = object.getClass(); type != null; type = type.getSuperclass()) {
      try {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
      } catch (NoSuchFieldException ignored) {
        /* Look only through this actual object's hierarchy. */
      }
    }
    throw new NoSuchFieldException(name);
  }

  private static Number number(Object object, String name) throws ReflectiveOperationException {
    return (Number) read(object, name);
  }

  private static double numberUnchecked(Object object, String name) {
    try {
      return number(object, name).doubleValue();
    } catch (ReflectiveOperationException error) {
      throw new IllegalStateException(error);
    }
  }

  private static double callNumber(Object object, String name) throws ReflectiveOperationException {
    for (Class<?> type = object.getClass(); type != null; type = type.getSuperclass()) {
      try {
        Method method = type.getDeclaredMethod(name);
        method.setAccessible(true);
        return ((Number) method.invoke(object)).doubleValue();
      } catch (NoSuchMethodException ignored) {
        /* Find the existing read-only geometry method. */
      }
    }
    throw new NoSuchMethodException(name);
  }

  private static double callNumberUnchecked(Object object, String name) {
    try {
      return callNumber(object, name);
    } catch (ReflectiveOperationException error) {
      throw new IllegalStateException(error);
    }
  }

  JsonObject report() {
    var result = new JsonObject();
    result.addProperty("phase", phase);
    result.addProperty("complete", phase == 8);
    result.addProperty(
        "scope",
        "Native root input and passive existing private state; not a product input implementation or inferred cause.");
    result.add("observations", observations);
    result.add("cases", cases);
    result.add("setupControls", setupControls);
    result.add("focusedChildDragReceipts", ScrollInputAudit.events());
    return result;
  }
}
