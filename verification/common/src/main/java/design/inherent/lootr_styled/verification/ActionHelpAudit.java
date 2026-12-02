package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.NativeUi;
import java.lang.ref.WeakReference;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Passive mounted support text; this is not a paint, tooltip, or spoken-output witness. */
public final class ActionHelpAudit {
  private static final List<String> CAMERA =
      List.of("Rotate left", "Rotate right", "Zoom in", "Zoom out", "Frame subject", "Reset view");
  private static final JsonArray GROUPS = new JsonArray();
  private static final JsonArray ENTRIES = new JsonArray();
  private static WeakReference<Screen> root = new WeakReference<>(null);
  private static String location;
  private static JsonObject latest;

  private ActionHelpAudit() {}

  static void begin(Screen screen) {
    root = new WeakReference<>(screen);
    GROUPS.asList().clear();
    ENTRIES.asList().clear();
    location("appearance");
  }

  static void location(String value) {
    location = value;
    latest = null;
  }

  public static void observe(Component summary) {
    var screen = root.get();
    if (screen == null || NativeUi.current() != screen) return;
    String text = summary.getString();
    if (!CAMERA.stream().allMatch(text::contains)) return;
    if (text.length() > 4096) throw new IllegalStateException("Action help exceeded text bound");
    for (var value : GROUPS) {
      var previous = value.getAsJsonObject();
      if (previous.get("location").getAsString().equals(location)
          && previous.get("text").getAsString().equals(text)) {
        latest = previous;
        return;
      }
    }
    if (GROUPS.size() >= 32)
      throw new IllegalStateException("Action help exceeded observation bound");
    var row = new JsonObject();
    row.addProperty("location", location);
    row.addProperty("text", text);
    row.addProperty("rootDraw", FrameAudit.rootSequence(screen));
    GROUPS.add(row);
    latest = row;
  }

  static void entry(String location, Screen screen) {
    if (latest == null || !latest.get("location").getAsString().equals(location))
      throw new IllegalStateException("Current location has no mounted camera help observation");
    var row = new JsonObject();
    row.addProperty("location", location);
    row.add("group", latest.deepCopy());
    var controls = new JsonArray();
    for (String label : CAMERA) {
      var button = UiProbe.button(screen, label);
      if (button.active) throw new IllegalStateException("Unprepared camera action is enabled");
      var control = new JsonObject();
      control.addProperty("label", label);
      control.addProperty("active", button.active);
      control.addProperty("narration", NativeBindings.narration(button));
      controls.add(control);
    }
    row.add("controls", controls);
    ENTRIES.add(row);
  }

  static JsonObject report() {
    var result = new JsonObject();
    result.add("groups", GROUPS.deepCopy());
    result.add("entries", ENTRIES.deepCopy());
    return result;
  }
}
