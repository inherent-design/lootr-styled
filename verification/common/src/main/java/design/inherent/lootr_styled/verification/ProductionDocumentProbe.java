package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import design.inherent.lootr_styled.client.ClientRuntime;
import design.inherent.lootr_styled.client.NativeUi;
import design.inherent.lootr_styled.client.StylePreferences;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.edit.DraftEdit;
import design.inherent.reform.edit.DraftNode;
import design.inherent.reform.edit.DraftRevision;
import design.inherent.reform.minecraft.client.ClientDestination;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientEditor;
import design.inherent.reform.operation.DocumentActions;
import design.inherent.reform.operation.DocumentImports;
import design.inherent.reform.operation.OperationDescriptor.EntryPoint;
import design.inherent.reform.presentation.DestinationId;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Actual file conflict, imported complete draft, stale-target refusal, Stage and Undo. */
final class ProductionDocumentProbe {
  private enum Phase {
    CHOICE_FIRST,
    CHOICE_SECOND,
    CHOICE_SECOND_ACK,
    CHOICE_MENU_ONE,
    CHOICE_UNDO_ONE,
    CHOICE_UNDONE_ONE,
    CHOICE_MENU_TWO,
    CHOICE_UNDO_TWO,
    CHOICE_UNDONE_TWO,
    CHOICE_COMPLETE,
    OPEN,
    LOCAL_EDIT,
    DOCUMENT,
    RELOADED,
    CONFLICT,
    CHOICES,
    CHOICES_CAPTURE,
    RESOLVED,
    IMPORT_OPEN,
    IMPORT_SOURCE,
    IMPORT_PREVIEW,
    STALE_EDIT,
    STALE_REFUSAL,
    IMPORT_REFRESHED,
    IMPORT_STAGED,
    UNDO_OPEN,
    UNDONE,
    RESTORE_OPEN,
    RESTORE_SOURCE,
    RESTORE_PREVIEW,
    RESTORE_STAGED,
    SAVED,
    CLOSED
  }

  private static final FieldPath MODELS = FieldPath.ROOT.field("models");
  private static final FieldPath ARTWORK = FieldPath.ROOT.field("artwork");
  private static final FieldPath ENABLED = FieldPath.ROOT.field("enabled");
  private static final FieldPath FRESH = FieldPath.ROOT.field("freshObjects");
  private final Screen parent, root;
  private final Path settings, imported, restore, externalCopy;
  private final ClientSettings original;
  private final byte[] initialSavedBytes;
  private final String firstFresh, secondFresh;
  private final JsonArray choiceHistory = new JsonArray();
  private final JsonArray captureFrames = new JsonArray();
  private final JsonArray captureInputs = new JsonArray();
  private long choiceFrame = -1;
  private final String localModels;
  private final UUID generation;
  private final ClientEditingWorkflow workflow;
  private final CompletableFuture<?> admission;
  private final JsonObject result = new JsonObject();
  private ClientEditor<ClientSettings> editor;
  private CompletableFuture<?> pending;
  private byte[] external;
  private boolean restoringSave;
  private FrameCapture frameCapture;
  private DocumentImports.Preview comparison;
  private DraftRevision beforeStale;
  private Map<String, String> beforeImport;
  private Phase phase = Phase.CHOICE_FIRST;
  private int ticks;

  ProductionDocumentProbe(Minecraft mc) throws Exception {
    parent = NativeUi.current();
    settings = ClientRuntime.configuration().root().resolve("settings.json");
    initialSavedBytes = Files.readAllBytes(settings);
    original = ClientSettings.parse(initialSavedBytes);
    var choices = ClientSettings.Fresh.values();
    firstFresh = choices[(original.fresh().ordinal() + 1) % choices.length].name();
    secondFresh = choices[(original.fresh().ordinal() + 2) % choices.length].name();
    result.add("nativeChoiceHistory", choiceHistory);
    result.add("captureFrames", captureFrames);
    result.add("captureInputs", captureInputs);
    generation = PreviewProbeAccess.generation(PreviewProbeAccess.activePack());
    imported =
        mc.gameDirectory.toPath().resolve("lootr-styled-import-values.json").toAbsolutePath();
    restore =
        mc.gameDirectory.toPath().resolve("lootr-styled-restore-values.json").toAbsolutePath();
    externalCopy =
        mc.gameDirectory.toPath().resolve("lootr-styled-external-settings.json").toAbsolutePath();
    var values = JsonParser.parseString(original.toJson()).getAsJsonObject();
    values.remove("format");
    Files.writeString(restore, values.toString());
    values.addProperty("enabled", false);
    values.addProperty("models", "bad id");
    values.addProperty("artwork", "missing:import");
    values.addProperty("freshObjects", "OFF");
    Files.writeString(imported, values.toString());
    localModels =
        (original.models().equals(ClientSettings.VANILLA)
                ? ClientSettings.DEFAULTS.models()
                : ClientSettings.VANILLA)
            .toString();
    workflow = StylePreferences.open(parent);
    root = workflow.screen();
    NativeUi.open(root);
    admission =
        WorkflowReveal.field(workflow, StyleSettingsStore.DEFINITION, FRESH)
            .thenAccept(value -> editor = value);
  }

  JsonObject tick(Minecraft mc) throws Exception {
    if (++ticks > 400)
      throw new IllegalStateException("Production document timed out: " + phase + ": " + result);
    if (!admission.isDone()) return null;
    admission.join();
    if (!generation.equals(PreviewProbeAccess.generation(PreviewProbeAccess.activePack())))
      throw new IllegalStateException("Document inspection reloaded resources");
    if (external != null
        && !restoringSave
        && !Arrays.equals(external, Files.readAllBytes(settings)))
      throw new IllegalStateException("Conflict or import wrote settings without an explicit save");
    if (phase != Phase.CLOSED
        && (NativeUi.current() != root || workflow.editor(StyleSettingsStore.DEFINITION) != editor))
      throw new IllegalStateException("Document action replaced its actual root or owner");
    switch (phase) {
      case CHOICE_FIRST -> {
        if (busy() || !editor.canSubmit() || !presentChoice()) return null;
        choiceObservation("before");
        pressFresh();
        next(Phase.CHOICE_SECOND);
      }
      case CHOICE_SECOND -> {
        if (busy() || !raw("freshObjects").equals(firstFresh) || !presentChoice()) return null;
        choiceObservation("first-choice");
        pressFresh();
        next(Phase.CHOICE_SECOND_ACK);
      }
      case CHOICE_SECOND_ACK -> {
        if (busy() || !raw("freshObjects").equals(secondFresh)) return null;
        choiceObservation("second-choice");
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(Phase.CHOICE_MENU_ONE);
      }
      case CHOICE_MENU_ONE -> {
        if (!ready() || !UiProbe.hasButton(root, "Document actions…")) return null;
        press("Document actions…");
        next(Phase.CHOICE_UNDO_ONE);
      }
      case CHOICE_UNDO_ONE -> {
        if (!UiProbe.hasButton(root, "Undo") || !UiProbe.button(root, "Undo").active) return null;
        press("Undo");
        next(Phase.CHOICE_UNDONE_ONE);
      }
      case CHOICE_UNDONE_ONE -> {
        if (busy() || raw("freshObjects").equals(secondFresh)) return null;
        choiceObservation("first-undo");
        if (!raw("freshObjects").equals(firstFresh))
          throw new IllegalStateException(
              "Discrete Fresh Objects choices lost an Undo step: expected "
                  + firstFresh
                  + ", observed "
                  + raw("freshObjects"));
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(Phase.CHOICE_MENU_TWO);
      }
      case CHOICE_MENU_TWO -> {
        if (!ready() || !UiProbe.hasButton(root, "Document actions…")) return null;
        press("Document actions…");
        next(Phase.CHOICE_UNDO_TWO);
      }
      case CHOICE_UNDO_TWO -> {
        if (!UiProbe.hasButton(root, "Undo") || !UiProbe.button(root, "Undo").active) return null;
        press("Undo");
        next(Phase.CHOICE_UNDONE_TWO);
      }
      case CHOICE_UNDONE_TWO -> {
        if (busy() || raw("freshObjects").equals(firstFresh)) return null;
        choiceObservation("second-undo");
        if (!raw("freshObjects").equals(original.fresh().name()))
          throw new IllegalStateException("Second Fresh Objects Undo did not restore the original");
        result.addProperty("nativeChoiceUndoStepsPreserved", true);
        pending =
            WorkflowReveal.view(
                workflow,
                StyleSettingsStore.DEFINITION,
                DestinationId.parse("lootr_styled:profiles_page"));
        next(Phase.CHOICE_COMPLETE);
      }
      case CHOICE_COMPLETE -> {
        if (!ready()) return null;
        next(Phase.OPEN);
      }
      case OPEN -> {
        pending = edit(MODELS, localModels);
        next(Phase.LOCAL_EDIT);
      }
      case LOCAL_EDIT -> {
        if (!ready()) return null;
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(Phase.DOCUMENT);
      }
      case DOCUMENT -> {
        if (!ready() || !UiProbe.hasButton(root, "Document actions…")) return null;
        var changed = JsonParser.parseString(original.toJson()).getAsJsonObject();
        changed.addProperty("models", "missing:external");
        changed.addProperty("artwork", "lootr_styled:vanilla");
        external = changed.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(settings, external);
        Files.write(externalCopy, external);
        press("Document actions…");
        next(Phase.RELOADED);
      }
      case RELOADED -> {
        if (!UiProbe.hasButton(root, "Reload saved")) return null;
        press("Reload saved");
        next(Phase.CONFLICT);
      }
      case CONFLICT -> {
        if (busy() || editor.view().review().isEmpty()) return null;
        if (workflow.conflictInspection().isEmpty()) {
          if (!UiProbe.hasButton(root, "Review conflict…")
              || !UiProbe.button(root, "Review conflict…").active) return null;
          press("Review conflict…");
        }
        next(Phase.CHOICES);
      }
      case CHOICES -> {
        var view = workflow.conflictInspection().orElse(null);
        if (view == null || view.reviewedInput().isEmpty()) return null;
        var review = view.reviewedInput().orElseThrow();
        var fields = review.entries().stream().map(value -> value.path()).toList();
        if (!fields.contains(MODELS) || !fields.contains(ARTWORK) || editor.canSubmit())
          throw new IllegalStateException(
              "Conflict omitted compared profile fields or permits save");
        result.addProperty("conflictSameOwnerRoot", true);
        result.addProperty("comparedModelsAndArtwork", true);
        var compared = new JsonArray();
        for (var entry : review.entries()) {
          var facts = new JsonObject();
          facts.addProperty("path", entry.path().toString());
          facts.addProperty("baseline", entry.baseline());
          facts.addProperty("observed", entry.observed());
          facts.addProperty("draft", entry.draft());
          compared.add(facts);
        }
        result.add("conflictValues", compared);
        for (var entry : review.entries()) {
          int attempts = 0;
          while (true) {
            var cycle = (CycleButton<?>) view.choiceControl(entry.path()).orElseThrow();
            if (cycle.getMessage().getString().contains("Your draft")) break;
            if (++attempts > 4)
              throw new IllegalStateException("Conflict choice did not select draft");
            NativeBindings.press(cycle);
          }
        }
        if (!UiProbe.button(root, "Resolve draft").active) return null;
        next(Phase.CHOICES_CAPTURE);
      }
      case CHOICES_CAPTURE -> {
        if (ticks < 4) return null;
        var view = workflow.conflictInspection().orElseThrow();
        var selected = new JsonObject();
        for (var entry : view.reviewedInput().orElseThrow().entries())
          selected.addProperty(
              entry.path().toString(),
              view.choiceControl(entry.path()).orElseThrow().getMessage().getString());
        result.add("nativeConflictChoices", selected);
        if (!UiProbe.button(root, "Resolve draft").active)
          throw new IllegalStateException("Conflict choices did not survive their native rebuild");
        if (!capture(mc, "production-document-conflict")) return null;
        next(Phase.RESOLVED);
      }
      case RESOLVED -> {
        press("Resolve draft");
        next(Phase.IMPORT_OPEN);
      }
      case IMPORT_OPEN -> {
        if (busy()
            || workflow.conflictInspection().isPresent()
            || editor.view().review().isPresent()) return null;
        result.add("actualResolvedDraft", facts(values()));
        if (!raw("models").equals(localModels)
            || !raw("artwork").equals(original.artwork().toString()))
          throw new IllegalStateException("Conflict resolution did not retain chosen draft fields");
        result.addProperty("resolutionDoesNotSave", true);
        result.add("resolvedDraft", facts(values()));
        openImport();
        next(Phase.IMPORT_SOURCE);
      }
      case IMPORT_SOURCE -> {
        if (!ready() || workflow.importInspection().isEmpty()) return null;
        drop(imported);
        next(Phase.IMPORT_PREVIEW);
      }
      case IMPORT_PREVIEW -> {
        if (!previewReady()) return null;
        comparison = workflow.importInspection().orElseThrow().reviewedInput().orElse(null);
        if (comparison == null) {
          press("Preview import");
          return null;
        }
        requireValueFormat(comparison);
        if (!comparison.stageable() || comparison.importedValidation().valid())
          throw new IllegalStateException(
              "Repairable bad profile input did not remain a stageable draft");
        beforeStale = DraftRevision.of(editor.view().snapshot().orElseThrow());
        result.addProperty("firstImportComparison", comparison.id().toString());
        pending = edit(ENABLED, "false");
        next(Phase.STALE_EDIT);
      }
      case STALE_EDIT -> {
        if (!ready() || !previewReady()) return null;
        if (beforeStale.equals(DraftRevision.of(editor.view().snapshot().orElseThrow())))
          throw new IllegalStateException("The stale-target control did not change the draft");
        next(Phase.STALE_REFUSAL);
      }
      case STALE_REFUSAL -> {
        if (ticks < 4) return null;
        if (UiProbe.button(root, "Stage draft").active
            || workflow.importInspection().orElseThrow().reviewedInput().orElseThrow()
                != comparison)
          throw new IllegalStateException(
              "Old import comparison permits staging against a newer draft");
        result.addProperty("staleImportTargetRefused", true);
        beforeImport = values();
        result.add("draftBeforeImport", facts(beforeImport));
        press("Preview import");
        next(Phase.IMPORT_REFRESHED);
      }
      case IMPORT_REFRESHED -> {
        var review = workflow.importInspection().orElseThrow().reviewedInput().orElse(null);
        if (review == null || review == comparison || !previewReady()) return null;
        requireValueFormat(review);
        if (!review.stageable() || !UiProbe.button(root, "Stage draft").active) return null;
        if (!capture(mc, "production-document-import")) return null;
        next(Phase.IMPORT_STAGED);
      }
      case IMPORT_STAGED -> {
        press("Stage draft");
        next(Phase.UNDO_OPEN);
      }
      case UNDO_OPEN -> {
        if (busy() || workflow.importInspection().isPresent()) return null;
        if (!raw("models").equals("bad id")
            || !raw("artwork").equals("missing:import")
            || !raw("enabled").equals("false")
            || !raw("freshObjects").equals("OFF")
            || editor.canSubmit())
          throw new IllegalStateException(
              "Import omitted whole-draft fields or lost invalid input");
        result.addProperty("wholeDraftInvalidImportRetained", true);
        result.add("importedDraft", facts(values()));
        press("Document actions…");
        next(Phase.UNDONE);
      }
      case UNDONE -> {
        if (!UiProbe.hasButton(root, "Undo") || !UiProbe.button(root, "Undo").active) return null;
        press("Undo");
        next(Phase.RESTORE_OPEN);
      }
      case RESTORE_OPEN -> {
        if (busy() || UiProbe.hasButton(root, "Undo")) return null;
        if (!values().equals(beforeImport))
          throw new IllegalStateException("Undo did not restore the complete pre-import draft");
        if (!editor.canStage(MODELS)) return null;
        result.addProperty("undoRestoresCompleteDraft", true);
        openImport();
        next(Phase.RESTORE_SOURCE);
      }
      case RESTORE_SOURCE -> {
        if (!ready() || workflow.importInspection().isEmpty()) return null;
        drop(restore);
        next(Phase.RESTORE_PREVIEW);
      }
      case RESTORE_PREVIEW -> {
        if (!previewReady()) return null;
        var review = workflow.importInspection().orElseThrow().reviewedInput().orElse(null);
        if (review == null) {
          press("Preview import");
          return null;
        }
        requireValueFormat(review);
        if (!review.importedValidation().valid() || !UiProbe.button(root, "Stage draft").active)
          return null;
        press("Stage draft");
        next(Phase.RESTORE_STAGED);
      }
      case RESTORE_STAGED -> {
        if (busy()
            || workflow.importInspection().isPresent()
            || !editor.canSubmit()
            || !UiProbe.hasButton(root, "Save settings")
            || !UiProbe.button(root, "Save settings").active) return null;
        restoringSave = true;
        press("Save settings");
        next(Phase.SAVED);
      }
      case SAVED -> {
        if (busy() || !ClientSettings.parse(Files.readAllBytes(settings)).equals(original))
          return null;
        result.addProperty("originalSavedValuesRestored", true);
        result.addProperty("resourceGenerationUnchanged", true);
        press("Done");
        next(Phase.CLOSED);
      }
      case CLOSED -> {
        if (workflow.isOpen() || editor.isOpen() || NativeUi.current() != parent) return null;
        result.addProperty("closedCleanly", true);
        SearchPaintAudit.stop();
        return result;
      }
    }
    return null;
  }

  private boolean capture(Minecraft mc, String name) throws Exception {
    if (frameCapture == null) frameCapture = new FrameCapture(root);
    captureInputs.add(searchState(name, "before-poll"));
    if (!frameCapture.poll(mc, name)) return false;
    captureFrames.add(frameCapture.receipt(name));
    captureInputs.add(searchState(name, "after-completion"));
    result.add("nativeSearchPaint", SearchPaintAudit.snapshot());
    SearchPaintAudit.stop();
    frameCapture = null;
    return true;
  }

  private JsonObject searchState(String name, String observation) {
    if (captureInputs.size() >= 128)
      throw new IllegalStateException("Document capture exceeded its input-observation budget");
    var controls = UiProbe.children(root);
    if (controls.size() > 512)
      throw new IllegalStateException("Document capture exceeded its native-control budget");
    var matches =
        controls.stream()
            .filter(EditBox.class::isInstance)
            .map(EditBox.class::cast)
            .filter(input -> input.getMessage().getString().equals("Search settings"))
            .toList();
    if (matches.size() != 1)
      throw new IllegalStateException("English document fixture lacks one current search input");
    var input = matches.getFirst();
    SearchPaintAudit.watch(input, name);
    if (input.getValue().length() > 256)
      throw new IllegalStateException("Document capture search exceeds its observation budget");
    var row = new JsonObject();
    row.addProperty("name", name);
    row.addProperty("observation", observation);
    row.addProperty("loop", FrameAudit.sequence());
    row.addProperty("rootDraw", FrameAudit.rootSequence(root));
    row.addProperty("sameWorkflowRoot", NativeUi.current() == root);
    row.addProperty("searchIdentity", System.identityHashCode(input));
    row.addProperty("nativeClass", input.getClass().getName());
    row.addProperty("value", input.getValue());
    row.addProperty("focused", input.isFocused());
    row.addProperty("active", input.active);
    row.addProperty("visible", input.visible);
    row.addProperty("cursor", input.getCursorPosition());
    row.addProperty("x", input.getX());
    row.addProperty("y", input.getY());
    row.addProperty("width", input.getWidth());
    row.addProperty("height", input.getHeight());
    row.addProperty(
        "emptyUnfocusedVisible", input.getValue().isEmpty() && !input.isFocused() && input.visible);
    return row;
  }

  private CycleButton<?> freshControl() {
    var current = editor.form().fieldControl(FRESH).orElseThrow();
    if (!(current instanceof CycleButton<?> cycle) || !cycle.active || !cycle.visible)
      throw new IllegalStateException("Current Fresh Objects native cycle is unavailable");
    return cycle;
  }

  private void pressFresh() {
    var control = freshControl();
    double x = control.getX() + control.getWidth() / 2.0;
    double y = control.getY() + control.getHeight() / 2.0;
    var pointer = new JsonObject();
    pointer.addProperty("event", phase.name());
    pointer.addProperty("x", x);
    pointer.addProperty("y", y);
    pointer.addProperty("root", System.identityHashCode(root));
    pointer.addProperty("rawBefore", raw("freshObjects"));
    if (!result.has("choicePointerDispatches"))
      result.add("choicePointerDispatches", new JsonArray());
    result.getAsJsonArray("choicePointerDispatches").add(pointer);
    boolean handled = NativeBindings.pointerDown(root, x, y);
    pointer.addProperty("downHandled", handled);
    pointer.addProperty("upHandled", NativeBindings.pointerUp(root, x, y));
    if (!handled)
      throw new IllegalStateException("Root pointer refused current Fresh Objects choice");
  }

  private boolean presentChoice() {
    var control = freshControl();
    if (choiceFrame < 0) {
      if (!UiProbe.focusControl(root, control))
        throw new IllegalStateException("Fresh Objects native cycle is detached");
      choiceFrame = FrameAudit.rootSequence(root);
      return false;
    }
    var presented = new JsonObject();
    presented.addProperty("phase", phase.name());
    presented.addProperty("control", System.identityHashCode(control));
    presented.addProperty("caption", control.getMessage().getString());
    presented.addProperty("baselineRootDraw", choiceFrame);
    presented.addProperty("currentRootDraw", FrameAudit.rootSequence(root));
    presented.addProperty("focused", UiProbe.focusedPath(root, control));
    presented.addProperty("x", control.getX());
    presented.addProperty("y", control.getY());
    result.add("choicePresentation", presented);
    if (FrameAudit.rootSequence(root) <= choiceFrame) return false;
    if (!UiProbe.focusedPath(root, control))
      throw new IllegalStateException("Presented Fresh Objects cycle lost native focus");
    return true;
  }

  private void choiceObservation(String event) throws Exception {
    if (!Arrays.equals(initialSavedBytes, Files.readAllBytes(settings)))
      throw new IllegalStateException("Choice or Undo wrote settings without saving");
    var snapshot = editor.view().snapshot().orElseThrow();
    var revision = DraftRevision.of(snapshot);
    var row = new JsonObject();
    row.addProperty("event", event);
    row.addProperty("rawFreshObjects", ((DraftNode.Scalar) snapshot.draft().at(FRESH)).raw());
    row.addProperty("draftRevision", revision.toString());
    var structuredRevision = new JsonObject();
    structuredRevision.addProperty("document", revision.document().toString());
    structuredRevision.addProperty("context", revision.context().toString());
    structuredRevision.addProperty("session", revision.session().toString());
    structuredRevision.addProperty("generation", revision.generation());
    structuredRevision.addProperty("version", revision.version());
    structuredRevision.addProperty("sourceRevision", revision.sourceRevision());
    row.add("revision", structuredRevision);
    row.addProperty("rootDraw", FrameAudit.rootSequence(root));
    row.addProperty("sameEditor", workflow.editor(StyleSettingsStore.DEFINITION) == editor);
    row.addProperty("savedBytesUnchanged", true);
    choiceHistory.add(row);
  }

  private void openImport() {
    pending =
        workflow
            .navigation()
            .open(new ClientDestination.Import(StyleSettingsStore.DEFINITION.id()))
            .completion()
            .thenAccept(
                value -> {
                  if (value.outcome()
                      != design.inherent.reform.minecraft.client.NavigationAttempt.Outcome.REVEALED)
                    throw new IllegalStateException("Import was not revealed: " + value);
                })
            .toCompletableFuture();
  }

  private void drop(Path file) {
    root.onFilesDrop(List.of(file));
    if (workflow.importInspection().orElseThrow().reviewedInput().isPresent())
      throw new IllegalStateException("Dropping a file implicitly prepared an import");
    result.addProperty("importNoImplicitPreview", true);
  }

  private void requireValueFormat(DocumentImports.Preview preview) {
    if (!preview.format().id().toString().equals("reform:import/value_json")
        || preview.sourceSchemaVersion().isPresent())
      throw new IllegalStateException(
          "Import inferred native format1 instead of the selected value format");
    result.addProperty("importValueFormatDistinctFromNativeFile", true);
  }

  private boolean previewReady() {
    return UiProbe.hasButton(root, "Preview import")
        && UiProbe.button(root, "Preview import").active;
  }

  private CompletableFuture<?> edit(FieldPath path, String value) {
    var snapshot = editor.view().snapshot().orElseThrow();
    return DocumentActions.result(
            editor
                .actions()
                .edit(
                    EntryPoint.GUI,
                    new DraftEdit(snapshot.target(path), new DraftEdit.SetRaw(value))))
        .toCompletableFuture();
  }

  private String raw(String key) {
    return ((DraftNode.Scalar)
            editor.view().snapshot().orElseThrow().draft().at(FieldPath.ROOT.field(key)))
        .raw();
  }

  private Map<String, String> values() {
    return Map.of(
        "enabled",
        raw("enabled"),
        "models",
        raw("models"),
        "artwork",
        raw("artwork"),
        "freshObjects",
        raw("freshObjects"));
  }

  private static JsonObject facts(Map<String, String> values) {
    var result = new JsonObject();
    values.forEach(result::addProperty);
    return result;
  }

  private boolean ready() {
    if (!pending.isDone()) return false;
    pending.join();
    return !busy();
  }

  private boolean busy() {
    return workflow.documents().stream().anyMatch(ClientEditingWorkflow.DocumentState::busy);
  }

  private void press(String title) {
    var button = UiProbe.button(root, title);
    if (!button.active) throw new IllegalStateException("Inactive document control: " + title);
    NativeBindings.press(button);
  }

  private void next(Phase value) {
    phase = value;
    choiceFrame = -1;
    ticks = 0;
  }

  String progress() {
    return phase.toString();
  }

  JsonObject observations() {
    var facts = result.deepCopy();
    if (editor != null && editor.isOpen() && workflow.isOpen()) {
      try {
        facts.add("currentDraft", facts(values()));
        facts.addProperty("nativeCanStageModels", editor.canStage(MODELS));
        facts.addProperty("nativeCanSubmit", editor.canSubmit());
        facts.addProperty("currentNarration", root.getNarrationMessage().getString());
        var controls = new JsonObject();
        for (var path : List.of(MODELS, ARTWORK, FRESH))
          editor
              .form()
              .fieldControl(path)
              .ifPresent(
                  control ->
                      controls.addProperty(path.toString(), control.getMessage().getString()));
        facts.add("nativeFieldMessages", controls);
      } catch (RuntimeException unavailable) {
        facts.addProperty("observerStateUnavailable", unavailable.toString());
      }
    }
    return facts;
  }
}
