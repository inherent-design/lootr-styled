package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.NativeUi;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.screens.Screen;

/** Bounded passive receipts from the existing native focused-child drag method. */
public final class ScrollInputAudit {
  private static Screen root;
  private static final JsonArray events = new JsonArray();

  private ScrollInputAudit() {}

  static void begin(Screen owner) {
    root = owner;
  }

  static void end() {
    root = null;
  }

  public static void observed(ContainerEventHandler panel, boolean handled) {
    if (root == null || NativeUi.current() != root || events.size() >= 128) return;
    var row = new JsonObject();
    var focused = panel.getFocused();
    row.addProperty("panel", System.identityHashCode(panel));
    row.addProperty("panelClass", panel.getClass().getName());
    row.addProperty("child", focused == null ? 0 : System.identityHashCode(focused));
    row.addProperty("childClass", focused == null ? "none" : focused.getClass().getName());
    row.addProperty("handled", handled);
    events.add(row);
  }

  static JsonArray events() {
    return events.deepCopy();
  }
}
