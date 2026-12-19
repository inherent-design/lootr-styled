package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** Excluded, bounded raw observations of the original scrub widget; never drives an action. */
public final class ScalarGestureTrace {
  private static Object root, form, widget;
  private static JsonArray events = new JsonArray();
  private static boolean cancelled;

  private ScalarGestureTrace() {}

  static JsonArray arm(Object screen, Object settings, Object slider) {
    root = screen;
    form = settings;
    widget = slider;
    events = new JsonArray();
    cancelled = false;
    note("armed", slider);
    return events;
  }

  public static void cancel(Object source) {
    if (source != widget || raw(source, "capture") == null) return;
    cancelled = true;
    note("scalar-cancel-head", source);
  }

  public static void rebuild(String event, Object source) {
    if (source == root || source == form) note(event, source);
  }

  static boolean cancelled() {
    return cancelled;
  }

  private static void note(String event, Object source) {
    if (events.size() >= 48) return;
    var row = new JsonObject();
    row.addProperty("event", event);
    row.addProperty("source", source.getClass().getName());
    row.addProperty("sourceIdentity", System.identityHashCode(source));
    var panel = raw(root, "panel");
    row.addProperty("panelIdentity", panel == null ? 0 : System.identityHashCode(panel));
    row.addProperty("capture", String.valueOf(raw(widget, "capture")));
    row.addProperty("input", String.valueOf(raw(widget, "input")));
    row.addProperty("customRebuild", String.valueOf(raw(form, "customRebuild")));
    var stack = new JsonArray();
    for (var frame : StackWalker.getInstance().walk(s -> s.limit(28).toList()))
      stack.add(frame.toString());
    row.add("stack", stack);
    events.add(row);
  }

  private static Object raw(Object source, String name) {
    if (source == null) return null;
    for (Class<?> type = source.getClass(); type != null; type = type.getSuperclass()) {
      try {
        var field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(source);
      } catch (NoSuchFieldException absent) {
        // Continue through the actual native class hierarchy.
      } catch (ReflectiveOperationException failure) {
        throw new IllegalStateException("Passive gesture field unavailable: " + name, failure);
      }
    }
    throw new IllegalStateException("Passive gesture field absent: " + name);
  }
}
