package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientEditor;
import design.inherent.reform.minecraft.client.ClientEntryFacts;
import design.inherent.reform.minecraft.client.ClientUiInspectionSnapshot;
import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.DestinationId;
import design.inherent.reform.presentation.FormTarget;
import design.inherent.reform.presentation.ui.UiInspectionSnapshot;
import java.util.function.Supplier;

/** Explicit metadata captures of the original product trees, outside paint and projection. */
final class SemanticInspectionProbe {
  private static final UiInspectionSnapshot.Limits LIMITS = UiInspectionSnapshot.Limits.STANDARD;
  private final ClientEditingWorkflow workflow;
  private final ClientEditor<ClientSettings> editor;
  private final JsonArray observations = new JsonArray();
  private ClientUiInspectionSnapshot appearance, profiles;
  private FrameCapture factsLayoutCapture;

  SemanticInspectionProbe(ClientEditingWorkflow workflow, ClientEditor<ClientSettings> editor) {
    this.workflow = workflow;
    this.editor = editor;
  }

  boolean appearance() throws Exception {
    if (factsLayoutCapture == null) factsLayoutCapture = new FrameCapture(workflow.screen());
    if (!factsLayoutCapture.poll(
        net.minecraft.client.Minecraft.getInstance(), "semantic-setting-facts-layout"))
      return false;
    var captured =
        observe(
            "appearance",
            () ->
                editor
                    .form()
                    .componentInspection(new FormTarget.Section("group:selection"), LIMITS)
                    .orElseThrow(
                        () -> new IllegalStateException("Original Appearance tree absent")));
    if (!captured.metadata().locallyAttached()) return false;
    var field =
        editor
            .form()
            .componentInspection(new FormTarget.Field(FieldPath.ROOT.field("models")), LIMITS)
            .orElseThrow(() -> new IllegalStateException("Original Models tree absent"));
    if (!field.metadata().equals(captured.metadata()))
      throw new IllegalStateException("Models inspection did not use the original section tree");
    if (editor
        .form()
        .componentInspection(new FormTarget.Section("group:verification_unopened"), LIMITS)
        .isPresent()) throw new IllegalStateException("Inspection constructed an unknown section");
    if (!settingFacts()) return false;
    appearance = captured;
    return true;
  }

  /** Passive witness of the real generated form's cached facts; never calls its callback. */
  private boolean settingFacts() {
    try {
      var form = editor.form();
      var field = form.getClass().getDeclaredField("entryFactsSnapshot");
      field.setAccessible(true);
      Object value = field.get(form);
      if (!(value instanceof java.util.Map<?, ?> facts))
        throw new IllegalStateException("Original setting facts are not a map");
      if (facts.isEmpty()) return false;
      var expected =
          java.util.Set.of(
              FieldPath.ROOT.field("enabled"),
              FieldPath.ROOT.field("models"),
              FieldPath.ROOT.field("artwork"),
              FieldPath.ROOT.field("freshObjects"));
      if (!facts.keySet().equals(expected))
        throw new IllegalStateException("Setting facts replaced or omitted an original field");
      var row = new JsonObject();
      row.addProperty("location", "appearance-setting-facts");
      row.addProperty("formClass", form.getClass().getName());
      row.addProperty("sameEditor", workflow.editor(StyleSettingsStore.DEFINITION) == editor);
      var entries = new JsonArray();
      for (var path : expected) {
        if (!(facts.get(path) instanceof ClientEntryFacts observed))
          throw new IllegalStateException("Setting facts have the wrong native type");
        if (!observed.facts().stream()
            .map(fact -> fact.text().getString())
            .toList()
            .equals(java.util.List.of("Client", "Reload resources")))
          throw new IllegalStateException(
              "Native setting facts lost applicability or reload timing");
        if (observed.facts().get(1).icon() != ClientEntryFacts.Icon.RELOAD
            || observed.status().filter(ClientEntryFacts.Status::failure).isPresent())
          throw new IllegalStateException("Native setting facts contain an error or wrong timing");
        var entry = new JsonObject();
        entry.addProperty("path", path.toString());
        entry.addProperty("applicability", observed.facts().getFirst().text().getString());
        entry.addProperty("application", observed.facts().get(1).text().getString());
        entry.addProperty("informationFacts", observed.informationFacts().size());
        entry.addProperty("status", observed.status().map(s -> s.text().getString()).orElse(""));
        entries.add(entry);
      }
      row.add("entries", entries);
      row.add("factLayout", factLayout());
      row.add("factLayoutCapture", factsLayoutCapture.receipt("semantic-setting-facts-layout"));
      observations.add(row);
      return true;
    } catch (ReflectiveOperationException failed) {
      throw new IllegalStateException("Could not inspect the original form's cached facts", failed);
    }
  }

  /** Bounds from the original native panel, not reconstructed labels or replacement rows. */
  private JsonArray factLayout() throws ReflectiveOperationException {
    Object panel = read(workflow.screen(), "panel");
    if (!(read(panel, "entryFactWidgets") instanceof java.util.Map<?, ?> facts)
        || !(read(panel, "rows") instanceof java.util.List<?> rows))
      throw new IllegalStateException("Original form panel facts are unavailable");
    var result = new JsonArray();
    for (var original : rows) {
      Object key = read(original, "key");
      if (!(read(original, "controls") instanceof java.util.List<?> controls)
          || !(facts.get(key) instanceof java.util.List<?> footers)) continue;
      int bottom = Integer.MIN_VALUE;
      for (var control : controls)
        if (control instanceof net.minecraft.client.gui.components.AbstractWidget widget
            && widget.visible
            && widget.getHeight() > 0)
          bottom = Math.max(bottom, widget.getY() + widget.getHeight());
      if (bottom == Integer.MIN_VALUE) continue;
      for (var footer : footers) {
        if (!(footer instanceof net.minecraft.client.gui.components.AbstractWidget widget)
            || !widget.visible
            || widget.getHeight() <= 0) continue;
        if (widget.getY() < bottom)
          throw new IllegalStateException("Original setting fact overlaps its input: " + key);
        var observed = new JsonObject();
        observed.addProperty("row", key.toString());
        observed.addProperty("controlBottom", bottom);
        observed.addProperty("footerTop", widget.getY());
        observed.addProperty("footerHeight", widget.getHeight());
        observed.addProperty("footerIdentity", System.identityHashCode(widget));
        result.add(observed);
      }
    }
    if (result.isEmpty())
      throw new IllegalStateException("No original setting footer/input geometry was observed");
    return result;
  }

  private static Object read(Object owner, String name) throws ReflectiveOperationException {
    for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
      try {
        var field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
      } catch (NoSuchFieldException next) {
        // The original panel and its layout state can live at different native class depths.
      }
    }
    throw new NoSuchFieldException(name);
  }

  boolean profiles() {
    refused(appearance, "appearance-after-navigation");
    var captured =
        observe(
            "profiles",
            () ->
                workflow
                    .componentInspection(DestinationId.parse("lootr_styled:profiles_page"), LIMITS)
                    .orElseThrow(() -> new IllegalStateException("Original Profiles tree absent")));
    if (!captured.metadata().locallyAttached()) return false;
    if (workflow
        .componentInspection(DestinationId.parse("verification:unopened"), LIMITS)
        .isPresent()) throw new IllegalStateException("Inspection constructed an unknown view");
    profiles = captured;
    return true;
  }

  boolean beforeHide() {
    var captured =
        observe(
            "appearance-before-navigation",
            () ->
                editor
                    .form()
                    .componentInspection(new FormTarget.Section("group:selection"), LIMITS)
                    .orElseThrow());
    if (!captured.metadata().locallyAttached()) return false;
    appearance = captured;
    return true;
  }

  boolean beforeClose() {
    var captured =
        observe(
            "profiles-before-close",
            () ->
                workflow
                    .componentInspection(DestinationId.parse("lootr_styled:profiles_page"), LIMITS)
                    .orElseThrow());
    if (!captured.metadata().locallyAttached()) return false;
    profiles = captured;
    return true;
  }

  void closed() {
    refused(appearance, "appearance-old-after-close");
    refused(profiles, "profiles-old-after-close");
  }

  void closeOriginalOwner() {
    if (!editor.isOpen() || editor.view().dirty())
      throw new IllegalStateException("Owner retirement requires the original clean editor");
    editor.close();
    if (editor.isOpen() || !workflow.isOpen())
      throw new IllegalStateException("Document retirement did not retain the open workspace");
    refused(profiles, "profiles-after-original-editor-close");
  }

  private ClientUiInspectionSnapshot observe(
      String location, Supplier<ClientUiInspectionSnapshot> capture) {
    var before = editor.view();
    var snapshot = before.snapshot().orElseThrow();
    long reads = UiCostAudit.settingsReads();
    long discoveries = UiCostAudit.discoveries();
    long preparations = UiCostAudit.preparations();
    var search = ProfileSearchAudit.report();
    long started = System.nanoTime();
    ResourceLookupAudit.begin();
    int lookups;
    ClientUiInspectionSnapshot result;
    ClientUiInspectionSnapshot.Metadata metadata;
    try {
      result = capture.get();
      metadata = result.metadata();
      if (!metadata.equals(capture.get().metadata()))
        throw new IllegalStateException("Repeated inspection changed cached metadata");
    } finally {
      lookups = ResourceLookupAudit.end();
    }
    long elapsed = System.nanoTime() - started;
    if (workflow.editor(StyleSettingsStore.DEFINITION) != editor
        || !before.equals(editor.view())
        || reads != UiCostAudit.settingsReads()
        || discoveries != UiCostAudit.discoveries()
        || preparations != UiCostAudit.preparations()
        || !search.equals(ProfileSearchAudit.report())
        || lookups != 0) {
      var failed = new JsonObject();
      failed.addProperty("location", location);
      failed.addProperty("sameEditor", workflow.editor(StyleSettingsStore.DEFINITION) == editor);
      failed.addProperty("sameView", before.equals(editor.view()));
      failed.addProperty("settingsReads", UiCostAudit.settingsReads() - reads);
      failed.addProperty("catalogueDiscoveries", UiCostAudit.discoveries() - discoveries);
      failed.addProperty("preparations", UiCostAudit.preparations() - preparations);
      failed.addProperty("sameSearchEvents", search.equals(ProfileSearchAudit.report()));
      failed.addProperty("resourceLookups", lookups);
      observations.add(failed);
      throw new IllegalStateException("Inspection changed its owner or performed source work");
    }
    String text = metadata.toString();
    for (String privateText :
        new String[] {"lootr_styled:", "Default", "Vanilla", "Search profiles"})
      if (text.contains(privateText))
        throw new IllegalStateException("Inspection disclosed authored values or captions");
    if (metadata.drawn() != ClientUiInspectionSnapshot.Observation.UNOBSERVED
        || metadata.extracted() != ClientUiInspectionSnapshot.Observation.UNOBSERVED
        || metadata.presented() != ClientUiInspectionSnapshot.Observation.UNOBSERVED)
      throw new IllegalStateException("Metadata inferred unobserved presentation");
    var row = new JsonObject();
    row.addProperty("location", location);
    row.addProperty("context", snapshot.context().toString());
    row.addProperty("version", snapshot.version());
    row.addProperty("scopes", metadata.graph().scopes().size());
    row.addProperty("nodes", metadata.graph().nodes().size());
    row.addProperty("parts", metadata.parts().size());
    row.addProperty("controls", metadata.controls().size());
    row.addProperty("locallyAttached", metadata.locallyAttached());
    row.addProperty("attachment", metadata.attachment());
    row.addProperty("truncated", metadata.truncated());
    row.addProperty("elapsedNanos", elapsed);
    row.addProperty("settingsReads", UiCostAudit.settingsReads() - reads);
    row.addProperty("catalogueDiscoveries", UiCostAudit.discoveries() - discoveries);
    row.addProperty("preparations", UiCostAudit.preparations() - preparations);
    row.addProperty("resourceLookups", lookups);
    observations.add(row);
    if (observations.size() > 32)
      throw new IllegalStateException("Inspection observation exceeded its bound");
    return result;
  }

  private void refused(ClientUiInspectionSnapshot snapshot, String location) {
    if (snapshot == null) throw new IllegalStateException("No inspection captured at " + location);
    try {
      snapshot.metadata();
    } catch (PolicyRefusal expected) {
      var row = new JsonObject();
      row.addProperty("location", location);
      row.addProperty("refused", true);
      observations.add(row);
      return;
    }
    throw new IllegalStateException("Old inspection remained readable at " + location);
  }

  JsonArray report() {
    return observations.deepCopy();
  }
}
