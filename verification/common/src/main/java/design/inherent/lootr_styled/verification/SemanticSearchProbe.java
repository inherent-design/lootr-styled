package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.*;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.minecraft.client.*;
import design.inherent.reform.presentation.DestinationId;
import design.inherent.reform.presentation.graphics.GraphicLimits;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Real consumer search, original catalogue and monotonic passive submission observations. */
final class SemanticSearchProbe {
  private static final String FILTER = "Search fixture 0", EMPTY = "zzzz_no_profile";
  private static final long DEBOUNCE = 200_000_000L;
  private final Screen parent, root;
  private final ClientEditingWorkflow workflow;
  private final CompletableFuture<?> pending;
  private final Path settings;
  private final byte[] saved;
  private final BasicFileAttributes attributes;
  private final ClientSettings original;
  private final UUID generation;
  private final JsonArray observations = new JsonArray(),
      captures = new JsonArray(),
      edits = new JsonArray(),
      navigation = new JsonArray();
  private ClientEditor<ClientSettings> editor;
  private ClientGraphicHost host;
  private EditBox originalQuery;
  private FrameCapture capture;
  private int stage, ticks, identityChecks;
  private long edited, entered, oldEntered, emptyEntered, resetEntered, pagingStart, pagingEnd;
  private boolean complete;

  SemanticSearchProbe(Minecraft mc) throws Exception {
    settings = ClientRuntime.configuration().root().resolve("settings.json");
    saved = Files.readAllBytes(settings);
    attributes = Files.readAttributes(settings, BasicFileAttributes.class);
    original = ClientSettings.parse(saved);
    generation = PreviewProbeAccess.generation(PreviewProbeAccess.activePack());
    verifySource();
    parent = NativeUi.current();
    ProfileSearchAudit.begin();
    SemanticProfileAudit.begin();
    workflow = StylePreferences.open(parent);
    root = workflow.screen();
    NativeUi.open(root);
    pending =
        WorkflowReveal.view(
            workflow,
            StyleSettingsStore.DEFINITION,
            DestinationId.parse("lootr_styled:profiles_page"));
  }

  JsonObject tick(Minecraft mc) throws Exception {
    require(++ticks <= 900, "Search fixture stalled: " + report());
    unchanged();
    switch (stage) {
      case 0 -> {
        if (!pending.isDone()) return null;
        pending.join();
        editor = workflow.editor(StyleSettingsStore.DEFINITION);
        host =
            workflow.graphics(
                new GraphicLimits(16L << 20, 32L << 20, 16L << 20, 256, 128L << 20), 1);
        originalQuery = query();
        if (returned("", 0) == null) return null;
        edit("Search");
        edit("Search fixture");
        edited = edit(FILTER);
        next(1);
      }
      case 1 -> {
        var page = returned(FILTER, edited);
        if (page == null) return null;
        var submitted = oneSubmit(FILTER);
        require(
            submitted.get("nanos").getAsLong() - edited >= DEBOUNCE,
            "Automatic search submitted before its debounce deadline");
        require(
            ProfileSearchAudit.events("submit", "Search").isEmpty()
                && ProfileSearchAudit.events("submit", "Search fixture").isEmpty(),
            "Superseded rapid queries reached submission");
        require(
            page.getAsJsonArray("choices").size() == 63 && page.get("exhausted").getAsBoolean(),
            "Owned filtered catalogue is not exact");
        observe("debounced-latest", submitted.get("nanos").getAsLong() - edited);
        pagingStart = edit("");
        key("key.keyboard.enter");
        next(2);
      }
      case 2 -> {
        var page = returned("", pagingStart);
        if (page == null) return null;
        require(
            page.getAsJsonArray("choices").size() == 64 && page.get("next").getAsBoolean(),
            "Unfiltered catalogue did not exercise a full first page");
        listKey("key.keyboard.home");
        if (!listNarration().contains("Available profiles. Default")) {
          listKey("key.keyboard.home");
          return null;
        }
        if (!capture(mc, "semantic-search-first")) return null;
        listKey("key.keyboard.end");
        next(3);
      }
      case 3 -> {
        // End may itself request the next page through the original list boundary action.
        if (returned("", pagingStart, 64) == null) {
          var more = UiProbe.button(root, "More choices");
          if (more.active) NativeBindings.press(more);
          return null;
        }
        var page = returned("", pagingStart, 64);
        require(
            page.getAsJsonArray("choices").size() == 2
                && page.get("exhausted").getAsBoolean()
                && !page.get("next").getAsBoolean(),
            "Final catalogue page is not exact");
        listKey("key.keyboard.end");
        next(4);
      }
      case 4 -> {
        if (!listNarration().contains("Search fixture 062")) {
          listKey("key.keyboard.end");
          return null;
        }
        if (!capture(mc, "semantic-search-last")) return null;
        observe("paged-final", 0);
        pagingEnd = System.nanoTime();
        entered = edit("Vanilla");
        key("key.keyboard.enter");
        next(5);
      }
      case 5 -> {
        var page = returned("Vanilla", entered);
        if (page == null) return null;
        long elapsed = oneSubmit("Vanilla").get("nanos").getAsLong() - entered;
        require(
            elapsed >= 0 && elapsed < DEBOUNCE, "Enter did not flush before debounce eligibility");
        require(
            page.getAsJsonArray("choices").size() == 1,
            "Vanilla search is not a single real choice");
        listKey("key.keyboard.home");
        next(6);
      }
      case 6 -> {
        if (!listNarration().contains("Inherit resource packs")) {
          listKey("key.keyboard.home");
          return null;
        }
        observe("enter-flush", oneSubmit("Vanilla").get("nanos").getAsLong() - entered);
        oldEntered = edit("Search fixture 06");
        key("key.keyboard.enter");
        entered = edit("Default");
        key("key.keyboard.enter");
        next(7);
      }
      case 7 -> {
        if (returned("Default", entered) == null) return null;
        require(
            ProfileSearchAudit.events("submit", "Search fixture 06").size() == 1,
            "Prior explicit query was not actually submitted");
        listKey("key.keyboard.home");
        next(8);
      }
      case 8 -> {
        if (!listNarration().contains("Available profiles. Default")) {
          listKey("key.keyboard.home");
          return null;
        }
        observe("latest-explicit", 0);
        emptyEntered = edit(EMPTY);
        key("key.keyboard.enter");
        next(9);
      }
      case 9 -> {
        var page = returned(EMPTY, emptyEntered);
        if (page == null) return null;
        require(
            page.getAsJsonArray("choices").isEmpty()
                && page.get("exhausted").getAsBoolean()
                && !page.get("next").getAsBoolean(),
            "Empty search did not resolve as exhausted READY");
        if (!listNarration().contains("No choices in this window")) return null;
        require(
            !UiProbe.button(root, "More choices").active,
            "Empty exhausted search offers another page");
        if (!capture(mc, "semantic-search-empty")) return null;
        observe("resolved-empty", 0);
        resetEntered = edit("");
        key("key.keyboard.enter");
        next(10);
      }
      case 10 -> {
        if (returned("", resetEntered) == null) return null;
        require(
            query() == originalQuery && query().getValue().isEmpty(),
            "Search input was replaced or not cleared");
        verifySource();
        observe("reset", 0);
        workflow.close();
        NativeUi.open(parent);
        next(11);
      }
      case 11 -> {
        if (host.retainedInput().bytes() != 0
            || host.retainedOutput().bytes() != 0
            || host.nativeOwnership().bytes() != 0) return null;
        require(!workflow.isOpen(), "Search workflow remains open");
        complete = true;
        ProfileSearchAudit.end();
        return report();
      }
      default -> throw new IllegalStateException("Unknown search phase");
    }
    return null;
  }

  private void verifySource() throws Exception {
    var directory = settings.getParent();
    for (int i = 0; i < 63; i++) {
      var folder = directory.resolve("search_fixture_%03d".formatted(i));
      var path = folder.resolve("profile.json");
      require(
          !Files.isSymbolicLink(folder)
              && !Files.isSymbolicLink(path)
              && Files.readString(path)
                  .equals("{\"format\":1,\"title\":\"Search fixture %03d\"}\n".formatted(i)),
          "Owned search catalogue changed");
    }
  }

  private void unchanged() throws Exception {
    var now = Files.readAttributes(settings, BasicFileAttributes.class);
    require(
        Arrays.equals(saved, Files.readAllBytes(settings))
            && attributes.lastModifiedTime().equals(now.lastModifiedTime())
            && Objects.equals(attributes.fileKey(), now.fileKey()),
        "Search changed saved settings");
    require(
        generation.equals(PreviewProbeAccess.generation(PreviewProbeAccess.activePack())),
        "Search changed resource generation");
    require(SemanticProfileAudit.count() == 0, "Search or inspection prepared a preview");
    if (editor != null && workflow.isOpen()) {
      require(workflow.editor(StyleSettingsStore.DEFINITION) == editor, "Search replaced editor");
      require(
          editor
              .view()
              .snapshot()
              .orElseThrow()
              .inspect()
              .candidate()
              .orElseThrow()
              .value()
              .equals(original),
          "Search or highlighting changed the complete draft");
      identityChecks++;
    }
  }

  private EditBox query() {
    return UiProbe.children(root).stream()
        .filter(EditBox.class::isInstance)
        .map(EditBox.class::cast)
        .filter(w -> w.getMessage().getString().equals("Search profiles"))
        .findFirst()
        .orElseThrow();
  }

  private AbstractWidget list() {
    return UiProbe.children(root).stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .filter(w -> w.getMessage().getString().equals("Available profiles"))
        .findFirst()
        .orElseThrow();
  }

  private long edit(String text) {
    var query = query();
    require(UiProbe.focusControl(root, query), "Search input did not receive native focus");
    long start = System.nanoTime();
    query.setValue(text);
    query.setCursorPosition(text.length());
    query.setHighlightPos(text.length());
    // Dispatch polls the controlled caret/anchor even when Shift itself is not handled.
    NativeBindings.key(root, "key.keyboard.left.shift");
    var row = new JsonObject();
    row.addProperty("text", text);
    row.addProperty("beforeNanos", start);
    row.addProperty("afterNanos", System.nanoTime());
    row.addProperty("caret", query.getCursorPosition());
    row.addProperty("highlighted", query.getHighlighted());
    row.addProperty("focused", UiProbe.focusedPath(root, query));
    edits.add(row);
    return start;
  }

  private void key(String name) {
    require(NativeBindings.key(root, name), "Native query refused " + name);
  }

  private boolean listKey(String name) {
    var list = list();
    // Backend return precedes operation delivery and current native-control admission.
    if (!list.active || !list.visible) return false;
    require(UiProbe.focusControl(root, list), "Profile list did not receive native focus");
    net.minecraft.client.gui.components.events.GuiEventListener leaf = root;
    while (leaf
        instanceof net.minecraft.client.gui.components.events.ContainerEventHandler parent) {
      var child = parent.getFocused();
      if (child == null || child == leaf) break;
      leaf = child;
    }
    require(leaf == list && list.isFocused(), "Profile list is not the actual current focus leaf");
    boolean handled = NativeBindings.key(root, name);
    var row = new JsonObject();
    row.addProperty("stage", stage);
    row.addProperty("key", name);
    row.addProperty("nanos", System.nanoTime());
    row.addProperty("active", list.active);
    row.addProperty("visible", list.visible);
    row.addProperty("actualFocusLeaf", leaf == list);
    row.addProperty("handled", handled);
    row.addProperty("narration", NativeBindings.narration(list));
    require(navigation.size() < 128, "Native search navigation exceeded bound");
    navigation.add(row);
    require(handled, "Active/focused native profile list refused " + name + ": " + row);
    return true;
  }

  private String listNarration() {
    return NativeBindings.narration(list());
  }

  private JsonObject oneSubmit(String filter) {
    var rows = ProfileSearchAudit.events("submit", filter);
    require(rows.size() == 1, "Expected exactly one real submission for " + filter + ": " + rows);
    return rows.getFirst();
  }

  private JsonObject returned(String filter, long after) {
    return returned(filter, after, 0);
  }

  private JsonObject returned(String filter, long after, int offset) {
    return ProfileSearchAudit.events("backendReturn", filter).stream()
        .filter(
            row -> row.get("nanos").getAsLong() >= after && row.get("offset").getAsInt() == offset)
        .peek(
            row ->
                require(
                    row.get("availability").getAsString().equals("READY"),
                    "Search source not READY"))
        .findFirst()
        .orElse(null);
  }

  private void observe(String kind, long elapsed) {
    var row = new JsonObject();
    row.addProperty("kind", kind);
    row.addProperty("elapsedNanos", elapsed);
    row.addProperty("query", query().getValue());
    row.addProperty("listNarration", listNarration());
    row.addProperty("sameEditor", workflow.editor(StyleSettingsStore.DEFINITION) == editor);
    row.addProperty("providerCount", SemanticProfileAudit.count());
    observations.add(row);
  }

  private boolean capture(Minecraft mc, String name) throws Exception {
    if (capture == null) capture = new FrameCapture(root);
    if (!capture.poll(mc, name)) return false;
    captures.add(capture.receipt(name));
    capture = null;
    return true;
  }

  private void next(int value) {
    stage = value;
    ticks = 0;
  }

  String progress() {
    return Integer.toString(stage);
  }

  JsonObject report() {
    var result = new JsonObject();
    result.addProperty("stage", stage);
    result.addProperty("complete", complete);
    result.addProperty("catalogueProfiles", 66);
    result.addProperty("generatedProfiles", 63);
    result.addProperty("pagingStartNanos", pagingStart);
    result.addProperty("pagingEndNanos", pagingEnd);
    result.addProperty("debounceNanos", DEBOUNCE);
    result.addProperty("identityChecks", identityChecks);
    result.addProperty("oldExplicitEditNanos", oldEntered);
    result.addProperty("providerCount", SemanticProfileAudit.count());
    result.add("observations", observations);
    result.add("events", ProfileSearchAudit.report());
    result.add("edits", edits);
    result.add("navigation", navigation);
    result.add("captures", captures);
    if (host != null) {
      result.addProperty("retainedInputBytes", host.retainedInput().bytes());
      result.addProperty("retainedOutputBytes", host.retainedOutput().bytes());
      result.addProperty("nativeBytes", host.nativeOwnership().bytes());
    }
    return result;
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
