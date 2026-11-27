package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.lang.ref.WeakReference;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/**
 * Bounded themed draw requests from one actual list; no private row-state access or source work.
 */
public final class ListPaintAudit {
  private static WeakReference<AbstractWidget> target = new WeakReference<>(null);
  private static final ThreadLocal<JsonArray> drawing = new ThreadLocal<>();
  private static volatile JsonObject last = new JsonObject();
  private static long sequence;
  private static int clickEntries;
  private static int handledClicks;

  private ListPaintAudit() {}

  static void arm(AbstractWidget widget) {
    target = new WeakReference<>(widget);
    last = new JsonObject();
    sequence = 0;
    clickEntries = 0;
    handledClicks = 0;
  }

  public static void click(Object widget, boolean returned, boolean handled) {
    if (target.get() != widget) return;
    if (returned) {
      if (handled) handledClicks++;
    } else clickEntries++;
  }

  static JsonObject clicks() {
    var value = new JsonObject();
    value.addProperty("entries", clickEntries);
    value.addProperty("handledReturns", handledClicks);
    return value;
  }

  public static void begin(Object widget) {
    drawing.remove();
    if (target.get() == widget) drawing.set(new JsonArray());
  }

  public static void text(Component text, int x, int y) {
    var rows = drawing.get();
    if (rows == null) return;
    String plain = text.getString();
    if (rows.size() >= 16 || plain.length() > 512)
      throw new IllegalStateException("Native list paint observer exceeded bound");
    var row = new JsonObject();
    row.addProperty("text", plain);
    row.addProperty("x", x);
    row.addProperty("y", y);
    rows.add(row);
  }

  public static void end(Object widget) {
    var rows = drawing.get();
    drawing.remove();
    var actual = target.get();
    if (actual == null || actual != widget || rows == null) return;
    var result = new JsonObject();
    result.addProperty("sequence", ++sequence);
    result.addProperty("x", actual.getX());
    result.addProperty("y", actual.getY());
    result.addProperty("width", actual.getWidth());
    result.addProperty("height", actual.getHeight());
    result.add("rows", rows);
    last = result;
  }

  static JsonObject last() {
    return last.deepCopy();
  }

  static void close() {
    drawing.remove();
    target.clear();
  }
}
