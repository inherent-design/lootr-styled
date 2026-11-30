package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Bounded passive 1.21 native search-render evidence; no focus, text or painting changes. */
public final class SearchPaintAudit {
  private static EditBox watched, painting;
  private static String capture;
  private static final JsonArray rows = new JsonArray();

  private SearchPaintAudit() {}

  static void watch(EditBox input, String name) {
    watched = input;
    capture = name;
  }

  static JsonArray snapshot() {
    return rows.deepCopy();
  }

  static void stop() {
    watched = null;
    painting = null;
    capture = null;
  }

  public static void begin(EditBox input, Component hint) {
    if (input != watched) return;
    painting = input;
    var row = event("render-entry");
    row.addProperty("hintPresent", hint != null);
    row.addProperty("hint", hint == null ? "" : bounded(hint.getString()));
    row.addProperty("value", bounded(input.getValue()));
    row.addProperty("focused", input.isFocused());
    row.addProperty("visible", input.visible);
    row.addProperty("active", input.active);
    rows.add(row);
  }

  public static void end(EditBox input) {
    if (painting == input) painting = null;
  }

  public static void textReturned(
      Component text, int x, int y, int color, boolean shadow, boolean inScissor, int returned) {
    if (painting == null) return;
    var row = event("component-draw-return");
    row.addProperty("text", bounded(text.getString()));
    row.addProperty("x", x);
    row.addProperty("y", y);
    row.addProperty("color", color);
    row.addProperty("shadow", shadow);
    row.addProperty("originInScissor", inScissor);
    row.addProperty("returned", returned);
    rows.add(row);
  }

  private static JsonObject event(String kind) {
    if (rows.size() >= 256)
      throw new IllegalStateException("Native search paint exceeded its observation budget");
    var row = new JsonObject();
    row.addProperty("event", kind);
    row.addProperty("capture", capture);
    row.addProperty("loop", FrameAudit.sequence());
    row.addProperty("inputIdentity", System.identityHashCode(painting));
    return row;
  }

  private static String bounded(String text) {
    if (text.length() > 256)
      throw new IllegalStateException("Native search paint text exceeds its observation budget");
    return text;
  }
}
