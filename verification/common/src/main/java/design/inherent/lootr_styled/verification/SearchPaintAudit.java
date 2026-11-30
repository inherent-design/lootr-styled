package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.function.BiPredicate;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Bounded passive 1.21 native search-render evidence; no focus, text or painting changes. */
public final class SearchPaintAudit {
  private static EditBox watched, painting;
  private static String capture;
  private static final JsonArray rows = new JsonArray();
  private static BiPredicate<Integer, Integer> scissor;
  private static int vertices, outside, flushes;
  private static float minX, minY, minZ, maxX, maxY, maxZ;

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
    scissor = null;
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
    if (painting == input) {
      painting = null;
      scissor = null;
    }
  }

  public static boolean isPainting() {
    return painting != null;
  }

  public static void beginText(BiPredicate<Integer, Integer> currentScissor) {
    if (painting == null) return;
    scissor = currentScissor;
    vertices = outside = flushes = 0;
    minX = minY = minZ = Float.POSITIVE_INFINITY;
    maxX = maxY = maxZ = Float.NEGATIVE_INFINITY;
  }

  public static void vertex(float x, float y, float z) {
    if (scissor == null) return;
    if (++vertices > 1024 || !Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z))
      throw new IllegalStateException("Native search text exceeded its finite vertex budget");
    minX = Math.min(minX, x);
    minY = Math.min(minY, y);
    minZ = Math.min(minZ, z);
    maxX = Math.max(maxX, x);
    maxY = Math.max(maxY, y);
    maxZ = Math.max(maxZ, z);
    if (!scissor.test((int) Math.floor(x), (int) Math.floor(y))) outside++;
  }

  public static void flushReturned() {
    if (scissor != null) flushes++;
  }

  public static boolean isDrawingText() {
    return scissor != null;
  }

  public static void flushEntering(boolean enabled, int[] box, int[] viewport) {
    if (scissor == null) return;
    var row = event("flush-entry");
    row.addProperty("submittedVertices", vertices);
    row.addProperty("glScissorEnabled", enabled);
    var rectangle = new JsonArray();
    for (int value : box) rectangle.add(value);
    row.add("glScissorBox", rectangle);
    var view = new JsonArray();
    for (int value : viewport) view.add(value);
    row.add("glViewport", view);
    rows.add(row);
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
    row.addProperty("submittedVertices", vertices);
    row.addProperty("verticesOutsideNativeScissor", outside);
    row.addProperty("flushReturnsDuringCall", flushes);
    if (vertices > 0) {
      row.addProperty("minX", minX);
      row.addProperty("minY", minY);
      row.addProperty("minZ", minZ);
      row.addProperty("maxX", maxX);
      row.addProperty("maxY", maxY);
      row.addProperty("maxZ", maxZ);
    }
    rows.add(row);
    scissor = null;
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
