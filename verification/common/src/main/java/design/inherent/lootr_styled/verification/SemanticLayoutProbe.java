package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.reform.minecraft.client.ScrollFrame;
import design.inherent.reform.presentation.graphics.GraphicCamera;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Real window offers over the mounted product tree; no renderer or layout substitutions. */
final class SemanticLayoutProbe {
  private final Screen root;
  private final String location;
  private final List<EditBox> inputs;
  private final List<String> text;
  private final GraphicCamera camera;
  private final Object graphic;
  private final int preparations;
  private final int[][] sizes;
  private final String[] names = {
    "wide", "short", "height-return", "narrow", "width-return", "original"
  };
  private final JsonArray samples = new JsonArray();
  private int step;
  private long settleDraw = -1;
  private int observedWidth, observedHeight;
  private FrameCapture capture;
  private JsonObject baselineInput, currentInput;
  private JsonObject pendingSample;
  private long previewDrawBaseline;
  private int setup;
  private long setupDraw;
  private JsonObject acknowledgedInput;

  SemanticLayoutProbe(
      Minecraft mc, Screen root, String location, List<EditBox> inputs, GraphicCamera camera) {
    this.root = root;
    this.location = location;
    this.inputs = List.copyOf(inputs);
    this.text = inputs.stream().map(EditBox::getValue).toList();
    this.camera = camera;
    this.graphic = GraphicDrawAudit.lastRendered().graphic().get();
    this.preparations = SemanticProfileAudit.count();
    if (inputs.isEmpty() || graphic == null)
      throw new IllegalStateException("Missing layout baseline");
    var original = NativeBindings.windowSize(mc);
    sizes = new int[][] {{1280, 900}, {1280, 360}, {1280, 900}, {480, 900}, {1280, 900}, original};
    var query = inputs.getFirst();
    if (!UiProbe.focusControl(root, query)) throw new IllegalStateException("Query focus refused");
    setupDraw = FrameAudit.rootSequence(root);
  }

  String location() {
    return location;
  }

  boolean tick(Minecraft mc, List<EditBox> current, List<AbstractWidget> lists) throws Exception {
    if (step == sizes.length) return true;
    if (SemanticProfileAudit.count() != preparations)
      throw new IllegalStateException("Window reflow prepared another scene: " + report());
    if (setup < 2) {
      if (FrameAudit.rootSequence(root) <= setupDraw) return false;
      var query = current.getFirst();
      if (!current.equals(inputs) || !UiProbe.focusedPath(root, query))
        throw new IllegalStateException("Layout setup lost its current focused query: " + report());
      if (setup == 0) {
        query.setCursorPosition(Math.min(2, query.getValue().length()));
        query.setHighlightPos(0);
        // Admit the original native buffer through its current key callback after focused drawing.
        NativeBindings.key(root, "key.keyboard.left.shift");
        baselineInput = inputState(query);
        currentInput = baselineInput.deepCopy();
        setupDraw = FrameAudit.rootSequence(root);
        setup = 1;
        return false;
      }
      acknowledgedInput = inputState(query);
      if (query.getCursorPosition() != Math.min(2, text.getFirst().length())
          || !query
              .getHighlighted()
              .equals(text.getFirst().substring(0, Math.min(2, text.getFirst().length()))))
        throw new IllegalStateException(
            "Layout query baseline was not retained before resize: " + report());
      setup = 2;
      NativeBindings.resizeWindow(mc, sizes[0][0], sizes[0][1]);
      return false;
    }
    if (NativeBindings.screen(mc) != root
        || !NativeBindings.unobscured(mc)
        || !Arrays.equals(NativeBindings.windowSize(mc), sizes[step])) return false;
    long draw = FrameAudit.rootSequence(root);
    if (settleDraw < 0 || root.width != observedWidth || root.height != observedHeight) {
      observedWidth = root.width;
      observedHeight = root.height;
      settleDraw = draw;
      return false;
    }
    if (draw - settleDraw < 4) return false;
    if (!current.equals(inputs) || !current.stream().map(EditBox::getValue).toList().equals(text))
      throw new IllegalStateException("Reflow replaced query controls or text: " + report());
    var query = current.getFirst();
    currentInput = inputState(query);
    if (query.getCursorPosition() != Math.min(2, text.getFirst().length())
        || !query
            .getHighlighted()
            .equals(text.getFirst().substring(0, Math.min(2, text.getFirst().length())))
        || pendingSample == null && !UiProbe.focusedPath(root, query))
      throw new IllegalStateException("Reflow lost query caret, selection or focus: " + report());
    var sample = GraphicDrawAudit.lastRendered();
    if (!sample.camera().equals(camera) || sample.graphic().get() != graphic)
      throw new IllegalStateException("Reflow replaced graphic or camera: " + report());
    String name = "semantic-layout-" + location + "-" + names[step];
    var viewport =
        UiProbe.children(root).stream()
            .filter(AbstractWidget.class::isInstance)
            .map(AbstractWidget.class::cast)
            .filter(
                w ->
                    w.getMessage()
                        .getString()
                        .equals(
                            location.equals("appearance")
                                ? "Appearance preview"
                                : "Profile preview"))
            .findFirst()
            .orElseThrow();
    if (pendingSample != null) {
      if (!focusViewport(viewport)) return false;
      var rendered = GraphicDrawAudit.lastRendered();
      if (rendered.sequence() <= previewDrawBaseline
          || rendered.graphic().get() != graphic
          || !rendered.camera().equals(camera)) return false;
      if (capture == null) capture = new FrameCapture(root);
      if (!capture.poll(mc, name + "-viewport")) return false;
      pendingSample.addProperty("viewportFocused", UiProbe.focusedPath(root, viewport));
      pendingSample.addProperty("viewportFullyVisible", true);
      pendingSample.addProperty("previewDrawBaseline", previewDrawBaseline);
      pendingSample.addProperty("previewDrawSequence", rendered.sequence());
      pendingSample.add("visibleViewport", bounds(viewport));
      pendingSample.add("previewCapture", capture.receipt(name + "-viewport"));
      samples.add(pendingSample);
      pendingSample = null;
      if (++step == sizes.length) return true;
      if (!UiProbe.focusControl(root, query))
        throw new IllegalStateException("Query return refused");
      settleDraw = -1;
      capture = null;
      NativeBindings.resizeWindow(mc, sizes[step][0], sizes[step][1]);
      return false;
    }
    if (capture == null) capture = new FrameCapture(root);
    if (!capture.poll(mc, name)) return false;
    var a = lists.getFirst();
    var b = location.equals("appearance") ? lists.get(1) : viewport;
    boolean adjacent = Math.abs(a.getX() - b.getX()) > 100;
    var row = new JsonObject();
    row.addProperty("name", names[step]);
    row.addProperty("windowWidth", sizes[step][0]);
    row.addProperty("windowHeight", sizes[step][1]);
    row.addProperty("guiWidth", root.width);
    row.addProperty("guiHeight", root.height);
    row.addProperty("adjacent", adjacent);
    row.add("first", bounds(a));
    row.add("second", bounds(b));
    row.add("viewport", bounds(viewport));
    row.addProperty("query", query.getValue());
    row.addProperty("caret", query.getCursorPosition());
    row.addProperty("highlighted", query.getHighlighted());
    row.addProperty("focused", true);
    row.addProperty("sameControls", true);
    row.addProperty("sameGraphic", true);
    row.addProperty("camera", camera.toString());
    row.addProperty("preparations", preparations);
    row.add("capture", capture.receipt(name));
    pendingSample = row;
    boolean expectedAdjacent = step != 1 && step != 3;
    if (step < 5 && adjacent != expectedAdjacent)
      throw new IllegalStateException(
          "Browser did not follow finite width/height offer: " + report());
    if (viewport.getHeight() < 1 || viewport.getHeight() > 320)
      throw new IllegalStateException("Viewport ignored finite offer: " + report());
    previewDrawBaseline = GraphicDrawAudit.lastRendered().sequence();
    capture = null;
    return false;
  }

  private boolean focusViewport(AbstractWidget viewport) {
    if (!UiProbe.focusControl(root, viewport)) return false;
    var panel =
        UiProbe.children(root).stream()
            .filter(ScrollFrame.class::isInstance)
            .map(ScrollFrame.class::cast)
            .filter(p -> p.children().contains(viewport))
            .findFirst()
            .orElseThrow();
    double x = viewport.getX() + viewport.getWidth() / 2.0;
    boolean top = panel.isMouseOver(x, viewport.getY() + 1);
    boolean bottom = panel.isMouseOver(x, viewport.getY() + viewport.getHeight() - 1);
    if (!top || !bottom) {
      panel.mouseScrolled(x, root.height / 2.0, 0, bottom ? 1 : -1);
      return false;
    }
    double left = viewport.getX() + 1;
    double right = viewport.getX() + viewport.getWidth() - 1;
    double first = viewport.getY() + 1;
    double last = viewport.getY() + viewport.getHeight() - 1;
    if (!panel.isMouseOver(left, first)
        || !panel.isMouseOver(right, first)
        || !panel.isMouseOver(left, last)
        || !panel.isMouseOver(right, last))
      throw new IllegalStateException("Viewport corners exceed the native pane: " + report());
    return UiProbe.focusedPath(root, viewport);
  }

  private static JsonObject bounds(AbstractWidget widget) {
    var row = new JsonObject();
    row.addProperty("x", widget.getX());
    row.addProperty("y", widget.getY());
    row.addProperty("width", widget.getWidth());
    row.addProperty("height", widget.getHeight());
    return row;
  }

  private JsonObject inputState(EditBox query) {
    var result = bounds(query);
    result.addProperty("text", query.getValue());
    result.addProperty("caret", query.getCursorPosition());
    result.addProperty("highlighted", query.getHighlighted());
    result.addProperty("focusedPath", UiProbe.focusedPath(root, query));
    result.addProperty("isFocused", query.isFocused());
    result.addProperty("active", query.active);
    result.addProperty("visible", query.visible);
    result.addProperty("rootWidth", root.width);
    result.addProperty("rootHeight", root.height);
    return result;
  }

  JsonObject report() {
    var result = new JsonObject();
    result.addProperty("location", location);
    result.addProperty("step", step);
    result.addProperty("complete", step == sizes.length);
    result.add("samples", samples);
    result.addProperty("preparations", preparations);
    result.addProperty("setup", setup);
    result.addProperty("setupRootDraw", setupDraw);
    if (acknowledgedInput != null) result.add("acknowledgedInput", acknowledgedInput);
    if (baselineInput != null) result.add("baselineInput", baselineInput);
    if (currentInput != null) result.add("currentInput", currentInput);
    if (pendingSample != null) result.add("pendingSample", pendingSample);
    return result;
  }
}
