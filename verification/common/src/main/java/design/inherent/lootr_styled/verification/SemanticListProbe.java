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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/**
 * Native root pointer routing over the original list; observes themed draw requests and captures.
 */
final class SemanticListProbe {
  private static final List<String> FIRST =
      List.of("Default", "Inherit resource packs", "Local inherited profile", "Search fixture 000");
  private static final List<String> WHEEL =
      List.of(
          "Inherit resource packs",
          "Local inherited profile",
          "Search fixture 000",
          "Search fixture 001");
  private static final List<String> LAST =
      List.of(
          "Search fixture 059", "Search fixture 060", "Search fixture 061", "Search fixture 062");
  private final Screen parent, root;
  private final ClientEditingWorkflow workflow;
  private final CompletableFuture<?> pending;
  private final Path settings;
  private final byte[] saved;
  private final BasicFileAttributes attributes;
  private final ClientSettings original;
  private final UUID generation;
  private final Map<Path, byte[]> sources = new LinkedHashMap<>();
  private final JsonArray samples = new JsonArray(),
      captures = new JsonArray(),
      gestures = new JsonArray();
  private ClientEditor<ClientSettings> editor;
  private ClientGraphicHost host;
  private AbstractWidget list;
  private EditBox query;
  private FrameCapture capture;
  private long previousPaint;
  private int stage, ticks, identityChecks;
  private boolean complete;

  SemanticListProbe(Minecraft mc) throws Exception {
    settings = ClientRuntime.configuration().root().resolve("settings.json");
    saved = Files.readAllBytes(settings);
    attributes = Files.readAttributes(settings, BasicFileAttributes.class);
    original = ClientSettings.parse(saved);
    generation = PreviewProbeAccess.generation(PreviewProbeAccess.activePack());
    var directory = settings.getParent();
    sources.put(
        directory.resolve("default/profile.json"),
        Files.readAllBytes(directory.resolve("default/profile.json")));
    for (int i = 0; i < 63; i++) {
      var path = directory.resolve("search_fixture_%03d/profile.json".formatted(i));
      byte[] expected =
          ("{\"format\":1,\"title\":\"Search fixture %03d\"}\n".formatted(i))
              .getBytes(java.nio.charset.StandardCharsets.UTF_8);
      require(
          Arrays.equals(expected, Files.readAllBytes(path)),
          "Pointer catalogue is not the owned fixture");
      sources.put(path, expected);
    }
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
    require(++ticks <= 900, "Native list fixture stalled: " + report());
    unchanged();
    switch (stage) {
      case 0 -> {
        if (!pending.isDone()) return null;
        pending.join();
        editor = workflow.editor(StyleSettingsStore.DEFINITION);
        host =
            workflow.graphics(
                new GraphicLimits(16L << 20, 32L << 20, 16L << 20, 256, 128L << 20), 1);
        var pages = ProfileSearchAudit.events("backendReturn", "");
        if (pages.isEmpty()) return null;
        require(
            pages.getFirst().getAsJsonArray("choices").size() == 64,
            "Catalogue first page is not full");
        query = query();
        next(1);
      }
      case 1 -> {
        var more = UiProbe.button(root, "More choices");
        if (!more.active) return null;
        NativeBindings.press(more);
        next(2);
      }
      case 2 -> {
        var pages = ProfileSearchAudit.events("backendReturn", "");
        if (pages.size() < 2) return null;
        require(
            pages.size() == 2
                && pages.getLast().get("offset").getAsInt() == 64
                && pages.getLast().getAsJsonArray("choices").size() == 2,
            "Catalogue continuation is not exact");
        var mounted = list();
        if (!mounted.active || !mounted.visible) return null;
        list = mounted;
        ListPaintAudit.arm(list);
        next(3);
      }
      case 3 -> {
        if (!paintMatches(FIRST) || !capture(mc, "semantic-list-first")) return null;
        observe("first");
        double x = list.getX() + list.getWidth() / 2.0, y = list.getY() + list.getHeight() / 2.0;
        boolean handled = root.mouseScrolled(x, y, 0, -1);
        gesture("wheel", x, y, handled);
        require(handled, "Actual root did not route wheel to list");
        next(4);
      }
      case 4 -> {
        if (!paintMatches(WHEEL) || !capture(mc, "semantic-list-wheel")) return null;
        observe("wheel");
        double x = list.getRight() - 2, top = list.getY() + 4, bottom = list.getBottom() + 2;
        boolean down = NativeBindings.pointerDown(root, x, top);
        gesture("thumb-down", x, top, down);
        require(
            down && UiProbe.focusedPath(root, list),
            "Scrollbar press did not focus the actual list");
        boolean dragged = NativeBindings.pointerDrag(root, x, bottom, 0, bottom - top);
        gesture("thumb-drag", x, bottom, dragged);
        require(dragged, "Actual root did not route scrollbar drag");
        boolean up = NativeBindings.pointerUp(root, x, bottom);
        gesture("thumb-up", x, bottom, up);
        require(up, "Actual root did not release scrollbar drag");
        next(5);
      }
      case 5 -> {
        if (!paintMatches(LAST) || !capture(mc, "semantic-list-bar")) return null;
        observe("bar");
        require(
            UiProbe.focusControl(root, list) && UiProbe.focusedPath(root, list),
            "List Home focus refused");
        boolean handled = NativeBindings.key(root, "key.keyboard.home");
        gesture("home", list.getX(), list.getY(), handled);
        require(handled, "Native list refused Home after pointer use");
        next(6);
      }
      case 6 -> {
        if (!paintMatches(FIRST) || !capture(mc, "semantic-list-restored")) return null;
        observe("restored");
        require(
            ProfileSearchAudit.events("backendReturn", "").size() == 2,
            "List motion started another catalogue search");
        for (var source : sources.entrySet())
          require(
              Arrays.equals(source.getValue(), Files.readAllBytes(source.getKey())),
              "List changed an owned descriptor");
        workflow.close();
        NativeUi.open(parent);
        next(7);
      }
      case 7 -> {
        if (host.retainedInput().bytes() != 0
            || host.retainedOutput().bytes() != 0
            || host.nativeOwnership().bytes() != 0) return null;
        require(!workflow.isOpen(), "Pointer list workflow remains open");
        complete = true;
        ListPaintAudit.close();
        ProfileSearchAudit.end();
        return report();
      }
      default -> throw new IllegalStateException("Unknown pointer list phase");
    }
    return null;
  }

  private void unchanged() throws Exception {
    var now = Files.readAttributes(settings, BasicFileAttributes.class);
    require(
        Arrays.equals(saved, Files.readAllBytes(settings))
            && attributes.lastModifiedTime().equals(now.lastModifiedTime())
            && Objects.equals(attributes.fileKey(), now.fileKey()),
        "List changed saved settings");
    require(
        generation.equals(PreviewProbeAccess.generation(PreviewProbeAccess.activePack())),
        "List changed source generation");
    require(SemanticProfileAudit.count() == 0, "Scrolling or highlighting prepared a preview");
    if (editor != null && workflow.isOpen()) {
      require(
          workflow.editor(StyleSettingsStore.DEFINITION) == editor
              && editor
                  .view()
                  .snapshot()
                  .orElseThrow()
                  .inspect()
                  .candidate()
                  .orElseThrow()
                  .value()
                  .equals(original),
          "List replaced editor or changed complete draft");
      require(
          query == null || query() == query && query.getValue().isEmpty(),
          "List replaced or edited search input");
      require(list == null || list() == list, "List pointer motion replaced widget");
      identityChecks++;
    }
  }

  private AbstractWidget list() {
    return UiProbe.children(root).stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .filter(w -> w.getMessage().getString().equals("Available profiles"))
        .findFirst()
        .orElseThrow();
  }

  private EditBox query() {
    return UiProbe.children(root).stream()
        .filter(EditBox.class::isInstance)
        .map(EditBox.class::cast)
        .filter(w -> w.getMessage().getString().equals("Search profiles"))
        .findFirst()
        .orElseThrow();
  }

  private boolean paintMatches(List<String> expected) {
    var paint = ListPaintAudit.last();
    if (!paint.has("sequence") || paint.get("sequence").getAsLong() <= previousPaint) return false;
    var rows = paint.getAsJsonArray("rows");
    return rows.size() == expected.size()
        && java.util.stream.IntStream.range(0, rows.size())
            .allMatch(
                i ->
                    rows.get(i)
                        .getAsJsonObject()
                        .get("text")
                        .getAsString()
                        .equals(expected.get(i)));
  }

  private boolean capture(Minecraft mc, String name) throws Exception {
    if (capture == null) capture = new FrameCapture(root);
    if (!capture.poll(mc, name)) return false;
    captures.add(capture.receipt(name));
    capture = null;
    return true;
  }

  private void observe(String name) {
    var sample = ListPaintAudit.last();
    previousPaint = sample.get("sequence").getAsLong();
    sample.addProperty("name", name);
    sample.addProperty("sameList", list() == list);
    sample.addProperty("sameQuery", query() == query);
    sample.addProperty("sameEditor", workflow.editor(StyleSettingsStore.DEFINITION) == editor);
    samples.add(sample);
  }

  private void gesture(String name, double x, double y, boolean handled) {
    var row = new JsonObject();
    row.addProperty("name", name);
    row.addProperty("x", x);
    row.addProperty("y", y);
    row.addProperty("handled", handled);
    row.addProperty("active", list.active);
    row.addProperty("visible", list.visible);
    row.addProperty("focusedPath", UiProbe.focusedPath(root, list));
    row.addProperty("listFocused", list.isFocused());
    row.add("listClickCalls", ListPaintAudit.clicks());
    row.addProperty("attached", UiProbe.children(root).contains(list));
    var path = targetPath(root, x, y, 0);
    row.add("targetPath", path == null ? new JsonArray() : path);
    var focus = new JsonArray();
    net.minecraft.client.gui.components.events.GuiEventListener current = root;
    for (int depth = 0; current != null && depth < 16; depth++) {
      var node = new JsonObject();
      node.addProperty("class", current.getClass().getName());
      node.addProperty("identity", System.identityHashCode(current));
      node.addProperty("focused", current.isFocused());
      node.addProperty("target", current == list);
      node.addProperty("hit", current.isMouseOver(x, y));
      if (current instanceof AbstractWidget widget) {
        node.addProperty("label", widget.getMessage().getString());
        node.addProperty("x", widget.getX());
        node.addProperty("y", widget.getY());
        node.addProperty("width", widget.getWidth());
        node.addProperty("height", widget.getHeight());
      }
      focus.add(node);
      current =
          current instanceof net.minecraft.client.gui.components.events.ContainerEventHandler parent
              ? parent.getFocused()
              : null;
    }
    row.add("focusChain", focus);
    gestures.add(row);
  }

  private JsonArray targetPath(
      net.minecraft.client.gui.components.events.GuiEventListener node,
      double x,
      double y,
      int depth) {
    if (depth >= 32) return null;
    JsonArray result = null;
    if (node == list) result = new JsonArray();
    else if (node
        instanceof net.minecraft.client.gui.components.events.ContainerEventHandler parent) {
      for (var child : parent.children()) {
        result = targetPath(child, x, y, depth + 1);
        if (result != null) break;
      }
    }
    if (result == null) return null;
    var at = new JsonObject();
    at.addProperty("class", node.getClass().getName());
    at.addProperty("identity", System.identityHashCode(node));
    at.addProperty("focused", node.isFocused());
    at.addProperty("hit", node.isMouseOver(x, y));
    if (node instanceof net.minecraft.client.gui.components.events.ContainerEventHandler parent) {
      at.addProperty("dragging", parent.isDragging());
      at.addProperty("focusedChild", System.identityHashCode(parent.getFocused()));
    }
    var path = new JsonArray();
    path.add(at);
    path.addAll(result);
    return path;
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
    result.addProperty("identityChecks", identityChecks);
    result.addProperty("providerCount", SemanticProfileAudit.count());
    result.add("samples", samples);
    result.add("gestures", gestures);
    result.add("captures", captures);
    result.add("lastPaint", ListPaintAudit.last());
    result.add("searchEvents", ProfileSearchAudit.report());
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
