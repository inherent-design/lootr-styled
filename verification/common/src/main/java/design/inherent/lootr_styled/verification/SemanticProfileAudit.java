package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.presentation.graphics.CapturedGraphicRequest;
import design.inherent.reform.value.ValueType;
import java.util.ArrayList;
import java.util.List;

/** Passive bounded input observations; never retains a capture, scene, source, or native lease. */
public final class SemanticProfileAudit {
  private record Subject(String container, boolean looted, boolean open, float lid) {
    boolean opened() {
      return container.equals("BARREL") ? open : lid > 0;
    }

    JsonObject report() {
      var row = new JsonObject();
      row.addProperty("container", container);
      row.addProperty("looted", looted);
      row.addProperty("open", open);
      row.addProperty("lid", lid);
      row.addProperty("opened", opened());
      return row;
    }
  }

  private record Input(String basis, ClientSettings candidate, Subject subject) {}

  private static final List<Input> inputs = new ArrayList<>();
  private static boolean enabled;

  private SemanticProfileAudit() {}

  static void begin() {
    inputs.clear();
    enabled = true;
  }

  @SuppressWarnings("unchecked") // The intercepted provider owns this exact subject codec.
  public static void observe(CapturedGraphicRequest<?, ?> request, ValueType<?> type) {
    if (!enabled) return;
    if (inputs.size() >= 32)
      throw new IllegalStateException("Semantic input observer exceeded bound");
    var candidate = request.input().candidate().value();
    if (!(candidate instanceof ClientSettings settings))
      throw new IllegalStateException("Semantic provider received a different document");
    var encoded =
        ((ValueType<Object>) type)
            .codec()
            .encodeStart(com.mojang.serialization.JsonOps.INSTANCE, request.subject())
            .getOrThrow()
            .getAsJsonObject();
    if (!encoded.keySet().equals(java.util.Set.of("container", "looted", "open", "lid")))
      throw new IllegalStateException("Semantic provider subject schema changed");
    String container = encoded.get("container").getAsString();
    float lid = encoded.get("lid").getAsFloat();
    if (!java.util.Set.of("BARREL", "CHEST", "TRAPPED_CHEST").contains(container)
        || !Float.isFinite(lid)
        || lid < 0
        || lid > 1)
      throw new IllegalStateException("Semantic provider subject is outside its declared domain");
    var subject =
        new Subject(
            container,
            encoded.get("looted").getAsBoolean(),
            encoded.get("open").getAsBoolean(),
            lid);
    inputs.add(new Input(request.input().basis().kind().name(), settings, subject));
  }

  static boolean last(String basis, ClientSettings expected) {
    return !inputs.isEmpty()
        && inputs.getLast().basis().equals(basis)
        && inputs.getLast().candidate().equals(expected);
  }

  static boolean lastSubject(String container, boolean looted, boolean opened) {
    if (inputs.isEmpty()) return false;
    var subject = inputs.getLast().subject();
    return subject.container().equals(container)
        && subject.looted() == looted
        && subject.opened() == opened;
  }

  static int count() {
    return inputs.size();
  }

  static JsonArray report() {
    var result = new JsonArray();
    for (var input : inputs) {
      var row = new JsonObject();
      row.addProperty("basis", input.basis());
      row.addProperty("enabled", input.candidate().enabled());
      row.addProperty("models", input.candidate().models().toString());
      row.addProperty("artwork", input.candidate().artwork().toString());
      row.addProperty("freshObjects", input.candidate().fresh().name());
      row.add("subject", input.subject().report());
      result.add(row);
    }
    return result;
  }
}
