package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.reform.minecraft.client.ClientGraphicHost;

/** Bounded passive public reset call/return witness, with no private field access. */
public final class SemanticCameraAudit {
  private static JsonObject value;
  private static int calls;
  private static JsonArray methods;

  private SemanticCameraAudit() {}

  static void begin() {
    value = new JsonObject();
    calls = 0;
    methods = new JsonArray();
  }

  public static void before(ClientGraphicHost.View<?, ?> view) {
    if (value == null) return;
    if (++calls > 4) throw new IllegalStateException("Reset observer exceeded bound");
    value.addProperty("calls", calls);
    value.addProperty("viewIdentity", System.identityHashCode(view));
    value.addProperty("before", view.camera().toString());
  }

  public static void after(ClientGraphicHost.View<?, ?> view) {
    if (value != null) value.addProperty("after", view.camera().toString());
  }

  public static void method(String name, String edge, ClientGraphicHost.View<?, ?> view) {
    if (methods == null) return;
    if (methods.size() >= 32)
      throw new IllegalStateException("Camera method observer exceeded bound");
    var row = new JsonObject();
    row.addProperty("method", name);
    row.addProperty("edge", edge);
    row.addProperty("viewIdentity", System.identityHashCode(view));
    row.addProperty("camera", view.camera().toString());
    methods.add(row);
  }

  static JsonObject report() {
    var result = value == null ? new JsonObject() : value.deepCopy();
    if (!result.has("calls")) result.addProperty("calls", calls);
    if (methods != null) result.add("methods", methods.deepCopy());
    return result;
  }
}
