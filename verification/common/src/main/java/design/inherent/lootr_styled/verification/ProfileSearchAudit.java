package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.reform.reference.ReferencePage;
import design.inherent.reform.reference.ReferenceQuery;
import design.inherent.reform.reference.ReferenceStamp;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/** Passive real submission/backend timestamps; no substituted clock, resolver, or delivery. */
public final class ProfileSearchAudit {
  private static final List<JsonObject> EVENTS = new ArrayList<>();
  private static WeakReference<Object> actions = new WeakReference<>(null);
  private static boolean active;

  private ProfileSearchAudit() {}

  static synchronized void begin() {
    EVENTS.clear();
    actions.clear();
    active = true;
  }

  public static synchronized void actions(Object actual) {
    if (active) actions = new WeakReference<>(actual);
  }

  public static synchronized void submitted(Object actual, ReferenceQuery query) {
    if (active && actions.get() == actual) record("submit", query, null, null);
  }

  public static synchronized void backend(
      String kind, ReferenceStamp stamp, ReferenceQuery query, ReferencePage<?> result) {
    if (active && stamp.source().equals(StyleSettingsStore.PROFILES))
      record(kind, query, stamp, result);
  }

  private static void record(
      String kind, ReferenceQuery query, ReferenceStamp stamp, ReferencePage<?> result) {
    if (EVENTS.size() >= 128)
      throw new IllegalStateException("Profile search audit exceeded bound");
    var row = new JsonObject();
    row.addProperty("kind", kind);
    row.addProperty("nanos", System.nanoTime());
    row.addProperty("filter", query.filter());
    row.addProperty("match", query.match().name());
    row.addProperty("limit", query.limit());
    row.addProperty("offset", query.cursor().map(ReferenceQuery.Cursor::offset).orElse(0));
    if (stamp != null) row.addProperty("snapshot", stamp.snapshot().toString());
    if (result != null) {
      row.addProperty("availability", result.availability().name());
      row.addProperty("examined", result.examined());
      row.addProperty("exhausted", result.exhausted());
      row.addProperty("next", result.next().isPresent());
      var choices = new JsonArray();
      for (var choice : result.choices()) {
        var item = new JsonObject();
        item.addProperty("key", choice.key().toString());
        item.addProperty("label", choice.label());
        choices.add(item);
      }
      row.add("choices", choices);
    }
    EVENTS.add(row);
  }

  static synchronized List<JsonObject> events(String kind, String filter) {
    return EVENTS.stream()
        .filter(row -> row.get("kind").getAsString().equals(kind))
        .filter(row -> row.get("filter").getAsString().equals(filter))
        .map(JsonObject::deepCopy)
        .toList();
  }

  static synchronized JsonArray report() {
    var rows = new JsonArray();
    EVENTS.forEach(row -> rows.add(row.deepCopy()));
    return rows;
  }

  static synchronized void end() {
    active = false;
    actions.clear();
  }
}
