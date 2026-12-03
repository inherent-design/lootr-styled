package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.edit.DraftRevision;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientEditor;
import design.inherent.reform.presentation.graphics.GraphicCamera;
import java.lang.ref.WeakReference;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/** Native camera navigation on the original prepared domain graphic, without editing settings. */
final class SemanticViewportProbe {
  private static final String[] ACTIONS = {
    "orbit", "pan", "dolly", "wheel", "cancel", "frame", "reset", "restore"
  };
  private final Screen root;
  private final ClientEditingWorkflow workflow;
  private final ClientEditor<ClientSettings> editor;
  private final ClientSettings draft;
  private final DraftRevision originalRevision;
  private DraftRevision observedRevision;
  private final String location;
  private final GraphicCamera original;
  private final BooleanSupplier reveal;
  private final int preparations;
  private final JsonArray rows = new JsonArray();
  private AbstractWidget viewport;
  private WeakReference<design.inherent.reform.minecraft.client.ClientMeshGraphic> graphic;
  private GraphicCamera before;
  private JsonObject row;
  private JsonObject nativeAdmission;
  private JsonObject priorGeometry, layoutAdmission;
  private AbstractWidget geometryWidget;
  private FrameCapture capture;
  private long draw, rootDraw;
  private int step, phase, button, width, height;
  private double x, y;
  private double releaseDx = 12, releaseDy = 6;
  private int widgetX, widgetY;
  private boolean sameEditor, draftUnchanged, preparationsUnchanged, revisionUnchanged;
  private final JsonObject captureBoundary = new JsonObject();
  private final JsonObject reflowCapture = new JsonObject();
  private int reflowPhase;
  private GraphicCamera boundaryCamera;
  private int boundaryPhase;
  private double outsideX, outsideY;

  SemanticViewportProbe(
      Screen root,
      ClientEditingWorkflow workflow,
      String location,
      GraphicCamera original,
      BooleanSupplier reveal) {
    this.root = root;
    this.workflow = workflow;
    this.location = location;
    this.original = original;
    this.reveal = reveal;
    editor = workflow.editor(StyleSettingsStore.DEFINITION);
    draft = candidate();
    originalRevision = DraftRevision.of(editor.view().snapshot().orElseThrow());
    observedRevision = originalRevision;
    preparations = SemanticProfileAudit.count();
    require(
        original.pitch() == GraphicCamera.STANDARD.pitch()
            && original.zoom() == GraphicCamera.STANDARD.zoom()
            && original.panX() == 0
            && original.panY() == 0
            && Math.abs(original.yaw() - GraphicCamera.STANDARD.yaw()) == 15,
        "Unexpected original camera for native command restoration");
  }

  String location() {
    return location;
  }

  boolean tick(Minecraft mc) throws Exception {
    require(workflow.isOpen() && NativeBindings.screen(mc) == root, "Viewport lost its workflow");
    sameEditor = workflow.editor(StyleSettingsStore.DEFINITION) == editor;
    draftUnchanged = candidate().equals(draft);
    var snapshot = editor.view().snapshot().orElseThrow();
    revisionUnchanged = originalRevision.matches(snapshot);
    observedRevision = DraftRevision.of(snapshot);
    preparationsUnchanged = SemanticProfileAudit.count() == preparations;
    require(sameEditor, "Viewport replaced its editor");
    require(draftUnchanged, "Viewport navigation edited the complete draft");
    require(revisionUnchanged, "Viewport navigation changed the editor or source revision");
    require(preparationsUnchanged, "Viewport prepared another scene");
    if (step == ACTIONS.length) {
      if (!reflowCapture(mc)) return false;
      return captureBoundary(mc);
    }
    boolean windowActive = mc.isWindowActive();
    nativeAdmission = admission(windowActive);
    if (!windowActive) {
      require(phase == 0, "Native window became inactive during viewport navigation");
      return false; // Keep the existing fixture deadline; do not force an admission flag.
    }
    if (phase == 4) {
      String name = "semantic-viewport-" + location;
      if (!capture.poll(mc, name)) return false;
      row.add("capture", capture.receipt(name));
      advance();
      return false;
    }
    if (phase == 0) {
      if (!reveal.getAsBoolean()) return false;
      viewport =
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
      var sample = GraphicDrawAudit.lastRendered();
      before = sample.camera();
      graphic = sample.graphic();
      width = sample.width();
      height = sample.height();
      require(
          width > 0 && height > 0 && width <= viewport.getWidth() && height <= viewport.getHeight(),
          "Viewport has no admitted actual raster");
      int rasterX = viewport.getX() + (viewport.getWidth() - width) / 2;
      int rasterY = viewport.getY() + (viewport.getHeight() - height) / 2;
      widgetX = viewport.getX();
      widgetY = viewport.getY();
      x = rasterX + width / 2.0;
      y = rasterY + height / 2.0;
      draw = sample.sequence();
      row = new JsonObject();
      row.addProperty("action", ACTIONS[step]);
      nativeAdmission = admission(windowActive);
      row.add("nativeAdmission", nativeAdmission.deepCopy());
      row.addProperty("widgetIdentity", System.identityHashCode(viewport));
      row.addProperty("width", width);
      row.addProperty("height", height);
      row.addProperty("rasterX", rasterX);
      row.addProperty("rasterY", rasterY);
      row.add("pressGeometry", geometry());
      row.addProperty("preparations", preparations);
      row.add("before", camera(before));
      row.addProperty("narration", NativeBindings.narration(viewport));
      if (step <= 2 || step == 4) {
        button =
            step == 1
                ? InputConstants.MOUSE_BUTTON_RIGHT
                : step == 2 ? InputConstants.MOUSE_BUTTON_MIDDLE : InputConstants.MOUSE_BUTTON_LEFT;
        row.addProperty("nativeButton", button);
        boolean handled = NativeBindings.pointerDown(root, x, y, button);
        row.addProperty("downHandled", handled);
        row.addProperty("focusedPath", UiProbe.focusedPath(root, viewport));
        require(handled && UiProbe.focusedPath(root, viewport), "Native viewport press refused");
        rootDraw = FrameAudit.rootSequence(root);
        phase = 1;
        return false;
      }
      if (step == 3) {
        double offset = Math.min(20, width / 8.0);
        x += offset;
        row.addProperty("anchorX", 2 * offset / width);
        row.addProperty("anchorY", 0);
        row.addProperty("wheelDelta", 0.5);
        boolean handled = root.mouseScrolled(x, y, 0, 0.5);
        row.addProperty("wheelHandled", handled);
        require(handled, "Native viewport wheel refused");
      } else if (step == 5 || step == 6) {
        boolean handled = NativeBindings.key(root, step == 5 ? "key.keyboard.f" : "key.keyboard.r");
        row.addProperty("keyHandled", handled);
        require(handled, "Native viewport keyboard alternative refused");
      } else {
        var action =
            UiProbe.button(
                root,
                original.yaw() < GraphicCamera.STANDARD.yaw() ? "Rotate left" : "Rotate right");
        require(
            action.active && UiProbe.focusControl(root, action),
            "Original camera restoration command unavailable");
        double actionX = action.getX() + action.getWidth() / 2.0;
        double actionY = action.getY() + action.getHeight() / 2.0;
        var mouse = new JsonObject();
        mouse.addProperty("label", action.getMessage().getString());
        mouse.addProperty("x", actionX);
        mouse.addProperty("y", actionY);
        mouse.addProperty("attachedBefore", UiProbe.children(root).contains(action));
        boolean handled = NativeBindings.pointerDown(root, actionX, actionY);
        mouse.addProperty("downHandled", handled);
        mouse.addProperty("upHandled", NativeBindings.pointerUp(root, actionX, actionY));
        row.add("rootMouseAction", mouse);
        row.addProperty("buttonHandled", handled);
        require(handled, "Original native camera restoration refused");
      }
      phase = 2;
      return false;
    }
    if (phase == 1) {
      if (FrameAudit.rootSequence(root) <= rootDraw) return false;
      row.add("dragGeometry", geometry());
      boolean handled = NativeBindings.pointerDrag(root, x + 12, y + 6, button, 12, 6);
      row.addProperty("dragHandled", handled);
      require(handled, "Native viewport drag refused");
      phase = 2;
      return false;
    }
    if (step == 7 && !reveal.getAsBoolean()) return false;
    var sample = GraphicDrawAudit.lastRendered();
    if (sample.sequence() <= draw) return false;
    require(
        graphic.get() != null && sample.graphic().get() == graphic.get(),
        "Viewport navigation replaced its prepared graphic");
    require(UiProbe.children(root).contains(viewport), "Viewport retired during camera navigation");
    var actual = sample.camera();
    if (!row.has("firstPostDispatchGeometry")) row.add("firstPostDispatchGeometry", geometry());
    if ((step <= 2 || step == 4)
        && phase == 2
        && same(actual, before)
        && !row.has("captureRebaseContinuation")) {
      var pressed = row.getAsJsonObject("pressGeometry");
      var dragged = row.getAsJsonObject("dragGeometry");
      if (!sameBounds(pressed, dragged)) {
        var post = row.getAsJsonObject("firstPostDispatchGeometry");
        var current = geometry();
        if (current.get("renderSequence").getAsLong() <= post.get("renderSequence").getAsLong())
          return false;
        require(
            sameBounds(dragged, post) && sameBounds(post, current),
            "Rebased drag layout did not settle");
        for (var key : java.util.List.of("width", "height", "rasterWidth", "rasterHeight"))
          require(
              pressed.get(key).equals(current.get(key)), "Rebase changed the tested raster size");
        var continuation = new JsonObject();
        continuation.add("ignoredFirstDeltaCamera", camera(actual));
        continuation.add("settledGeometry", current);
        continuation.addProperty("sameCaptureNoReleaseOrRepress", true);
        releaseDx = 24;
        releaseDy = 12;
        continuation.addProperty("x", x + releaseDx);
        continuation.addProperty("y", y + releaseDy);
        continuation.addProperty("dx", 12);
        continuation.addProperty("dy", 6);
        boolean handled =
            NativeBindings.pointerDrag(root, x + releaseDx, y + releaseDy, button, 12, 6);
        continuation.addProperty("dragHandled", handled);
        row.add("captureRebaseContinuation", continuation);
        require(handled, "Same captured drag refused after the geometry rebase");
        draw = sample.sequence();
        return false;
      }
    }
    if (phase == 3) {
      if (!same(actual, before)) return false;
      row.addProperty("cancelRestored", true);
      row.addProperty("rootRetained", NativeBindings.screen(mc) == root);
      NativeBindings.pointerUp(root, x + releaseDx, y + releaseDy, button);
    } else if (step <= 2 || step == 4) {
      if (same(actual, before)) return false;
      if (step == 0 || step == 4) {
        near(actual.yaw(), before.yaw() + 12.0 * 360 / height);
        near(actual.pitch(), Math.max(-89, Math.min(89, before.pitch() + 6.0 * 360 / height)));
        near(actual.zoom(), before.zoom());
        near(actual.panX(), before.panX());
        near(actual.panY(), before.panY());
      } else if (step == 1) {
        near(actual.panX(), before.panX() + 24.0 / width);
        near(actual.panY(), before.panY() - 12.0 / height);
        near(actual.yaw(), before.yaw());
        near(actual.pitch(), before.pitch());
        near(actual.zoom(), before.zoom());
      } else anchored(actual, 24.0 / width, -12.0 / height, Math.pow(1.2, -0.3));
      if (step == 4) {
        row.add("gestureCamera", camera(actual));
        boolean handled = NativeBindings.escape(root);
        row.addProperty("escapeHandled", handled);
        require(
            handled && NativeBindings.screen(mc) == root, "Escape closed the viewport workflow");
        draw = sample.sequence();
        phase = 3;
        return false;
      }
      boolean handled = NativeBindings.pointerUp(root, x + releaseDx, y + releaseDy, button);
      row.addProperty("upHandled", handled);
      require(handled, "Native viewport release refused");
    } else if (step == 3) {
      if (same(actual, before)) return false;
      boolean positionRetained = viewport.getX() == widgetX && viewport.getY() == widgetY;
      row.addProperty("wheelViewportPositionRetained", positionRetained);
      require(positionRetained, "Wheel zoom changed the viewport screen position");
      anchored(actual, row.get("anchorX").getAsDouble(), 0, Math.sqrt(1.2));
    } else if (step == 5) {
      near(actual.yaw(), before.yaw());
      near(actual.pitch(), before.pitch());
      near(actual.zoom(), GraphicCamera.STANDARD.zoom());
      near(actual.panX(), 0);
      near(actual.panY(), 0);
    } else if (step == 6) {
      if (!same(actual, GraphicCamera.STANDARD)) return false;
    } else if (!same(actual, original)) return false;
    row.addProperty("sameGraphic", true);
    String narration = row.get("narration").getAsString();
    boolean help =
        narration.contains("Left-drag")
            && narration.contains("wheel")
            && narration.contains("Escape");
    row.addProperty("navigationHelpObserved", help);
    require(help, "Viewport navigation lacks its native narration hint");
    row.add("after", camera(actual));
    row.addProperty("drawBefore", draw);
    row.addProperty("drawAfter", sample.sequence());
    if (step == 1) {
      capture = new FrameCapture(root);
      phase = 4;
    } else advance();
    return false;
  }

  private JsonObject geometry() {
    var result = new JsonObject();
    result.addProperty("x", viewport.getX());
    result.addProperty("y", viewport.getY());
    result.addProperty("width", viewport.getWidth());
    result.addProperty("height", viewport.getHeight());
    var sample = GraphicDrawAudit.lastRendered();
    result.addProperty("rasterWidth", sample.width());
    result.addProperty("rasterHeight", sample.height());
    result.addProperty("renderSequence", sample.sequence());
    result.addProperty("rootSequence", FrameAudit.rootSequence(root));
    result.add("camera", camera(sample.camera()));
    return result;
  }

  private boolean stableLayout() {
    var current = geometry();
    if (geometryWidget != viewport) priorGeometry = null;
    geometryWidget = viewport;
    if (sameBounds(priorGeometry, current)
        && current.get("renderSequence").getAsLong()
            > priorGeometry.get("renderSequence").getAsLong()) {
      layoutAdmission = new JsonObject();
      layoutAdmission.add("previous", priorGeometry.deepCopy());
      layoutAdmission.add("current", current);
      return true;
    }
    priorGeometry = current;
    return false;
  }

  private static boolean sameBounds(JsonObject first, JsonObject second) {
    if (first == null || second == null) return false;
    for (var key : java.util.List.of("x", "y", "width", "height", "rasterWidth", "rasterHeight"))
      if (!first.get(key).equals(second.get(key))) return false;
    return true;
  }

  private boolean captureBoundary(Minecraft mc) {
    if (boundaryPhase == 4) return true;
    if (!mc.isWindowActive()) {
      require(boundaryPhase == 0, "Native window became inactive during outside capture");
      return false;
    }
    require(UiProbe.children(root).contains(viewport), "Outside capture lost its original widget");
    var sample = GraphicDrawAudit.lastRendered();
    require(
        graphic.get() != null && sample.graphic().get() == graphic.get(),
        "Outside capture replaced its prepared graphic");
    if (boundaryPhase == 0) {
      if (!reveal.getAsBoolean()) return false;
      if (!stableLayout()) return false;
      captureBoundary.add("layoutAdmission", layoutAdmission.deepCopy());
      boundaryCamera = sample.camera();
      require(same(boundaryCamera, original), "Outside capture lost the restored camera");
      int rasterX = viewport.getX() + (viewport.getWidth() - sample.width()) / 2;
      int rasterY = viewport.getY() + (viewport.getHeight() - sample.height()) / 2;
      x = rasterX + sample.width() / 2.0;
      y = rasterY + sample.height() / 2.0;
      outsideX = viewport.getX() + viewport.getWidth() + 24.0;
      outsideY = y + 6;
      captureBoundary.addProperty("viewportX", viewport.getX());
      captureBoundary.addProperty("viewportY", viewport.getY());
      captureBoundary.addProperty("viewportWidth", viewport.getWidth());
      captureBoundary.addProperty("viewportHeight", viewport.getHeight());
      captureBoundary.addProperty("pressX", x);
      captureBoundary.addProperty("pressY", y);
      captureBoundary.addProperty("dragX", outsideX);
      captureBoundary.addProperty("dragY", outsideY);
      captureBoundary.addProperty("insideAtPress", viewport.isMouseOver(x, y));
      captureBoundary.addProperty("outsideAtDrag", !viewport.isMouseOver(outsideX, outsideY));
      captureBoundary.addProperty("preparations", preparations);
      captureBoundary.add("before", camera(boundaryCamera));
      boolean handled = NativeBindings.pointerDown(root, x, y, InputConstants.MOUSE_BUTTON_LEFT);
      captureBoundary.addProperty("downHandled", handled);
      captureBoundary.addProperty("focusedPath", UiProbe.focusedPath(root, viewport));
      require(handled && UiProbe.focusedPath(root, viewport), "Outside capture press refused");
      rootDraw = FrameAudit.rootSequence(root);
      boundaryPhase = 1;
      return false;
    }
    if (boundaryPhase == 1) {
      if (FrameAudit.rootSequence(root) <= rootDraw) return false;
      boolean handled =
          NativeBindings.pointerDrag(
              root,
              outsideX,
              outsideY,
              InputConstants.MOUSE_BUTTON_LEFT,
              outsideX - x,
              outsideY - y);
      captureBoundary.addProperty("dragHandled", handled);
      require(handled, "Captured viewport drag outside its edge refused");
      draw = sample.sequence();
      boundaryPhase = 2;
      return false;
    }
    if (sample.sequence() <= draw) return false;
    if (boundaryPhase == 2) {
      if (same(sample.camera(), boundaryCamera)) return false;
      captureBoundary.add("gestureCamera", camera(sample.camera()));
      boolean handled = NativeBindings.escape(root);
      captureBoundary.addProperty("escapeHandled", handled);
      require(handled && NativeBindings.screen(mc) == root, "Outside cancellation closed workflow");
      draw = sample.sequence();
      boundaryPhase = 3;
      return false;
    }
    if (!same(sample.camera(), boundaryCamera)) return false;
    NativeBindings.pointerUp(root, outsideX, outsideY, InputConstants.MOUSE_BUTTON_LEFT);
    captureBoundary.add("after", camera(sample.camera()));
    captureBoundary.addProperty("cancelRestored", true);
    captureBoundary.addProperty("rootRetained", NativeBindings.screen(mc) == root);
    captureBoundary.addProperty("sameGraphic", true);
    captureBoundary.addProperty("complete", true);
    boundaryPhase = 4;
    return true;
  }

  private boolean reflowCapture(Minecraft mc) {
    if (reflowPhase == 7) return true;
    if (!mc.isWindowActive()) {
      require(reflowPhase == 0, "Window became inactive during captured reflow");
      return false;
    }
    var sample = GraphicDrawAudit.lastRendered();
    require(
        graphic.get() != null && sample.graphic().get() == graphic.get(),
        "Reflow replaced graphic");
    if (reflowPhase == 0) {
      if (!reveal.getAsBoolean() || !stableLayout()) return false;
      boundaryCamera = sample.camera();
      require(same(boundaryCamera, original), "Reflow lost the restored camera");
      x = viewport.getX() + viewport.getWidth() / 2.0;
      y = viewport.getY() + viewport.getHeight() / 2.0;
      reflowCapture.add("pressGeometry", geometry());
      reflowCapture.add("before", camera(boundaryCamera));
      boolean handled = NativeBindings.pointerDown(root, x, y, InputConstants.MOUSE_BUTTON_LEFT);
      reflowCapture.addProperty("downHandled", handled);
      require(handled && UiProbe.focusedPath(root, viewport), "Reflow capture press refused");
      rootDraw = FrameAudit.rootSequence(root);
      reflowPhase = 1;
      return false;
    }
    if (reflowPhase == 1) {
      if (FrameAudit.rootSequence(root) <= rootDraw) return false;
      var panel =
          UiProbe.children(root).stream()
              .filter(design.inherent.reform.minecraft.client.ScrollFrame.class::isInstance)
              .map(design.inherent.reform.minecraft.client.ScrollFrame.class::cast)
              .filter(value -> value.children().contains(viewport))
              .findFirst()
              .orElseThrow();
      int low = 0, high = (int) x;
      require(panel.isMouseOver(high, root.height / 2.0), "Reflow has no native parent hit");
      while (low < high) {
        int middle = low + (high - low) / 2;
        if (panel.isMouseOver(middle, root.height / 2.0)) high = middle;
        else low = middle + 1;
      }
      double gutter = low + 1;
      require(!viewport.isMouseOver(gutter, root.height / 2.0), "Reflow wheel hit the viewport");
      boolean handled = root.mouseScrolled(gutter, root.height / 2.0, 0, 1);
      reflowCapture.addProperty("gutterX", gutter);
      reflowCapture.addProperty("gutterY", root.height / 2.0);
      reflowCapture.addProperty("parentWheelHandled", handled);
      require(handled, "Native parent wheel refused during viewport capture");
      draw = sample.sequence();
      reflowPhase = 2;
      return false;
    }
    if (sample.sequence() <= draw) return false;
    if (reflowPhase == 2) {
      var current = geometry();
      var pressed = reflowCapture.getAsJsonObject("pressGeometry");
      if (sameBounds(pressed, current)) return false;
      for (var key : java.util.List.of("width", "height", "rasterWidth", "rasterHeight"))
        require(pressed.get(key).equals(current.get(key)), "Reflow changed the tested raster size");
      require(same(sample.camera(), boundaryCamera), "Parent wheel changed the viewport camera");
      reflowCapture.add("dragGeometry", current);
      boolean handled =
          NativeBindings.pointerDrag(root, x + 12, y + 6, InputConstants.MOUSE_BUTTON_LEFT, 12, 6);
      reflowCapture.addProperty("firstDragHandled", handled);
      require(handled, "First captured sample refused after parent scroll");
      draw = sample.sequence();
      reflowPhase = 3;
      return false;
    }
    if (reflowPhase == 3) {
      require(same(sample.camera(), boundaryCamera), "Geometry rebase jumped the camera");
      reflowCapture.add("ignoredFirstDeltaCamera", camera(sample.camera()));
      reflowCapture.add("postGeometry", geometry());
      draw = sample.sequence();
      reflowPhase = 4;
      return false;
    }
    if (reflowPhase == 4) {
      var current = geometry();
      require(
          sameBounds(reflowCapture.getAsJsonObject("postGeometry"), current),
          "Reflow did not settle");
      reflowCapture.add("settledGeometry", current);
      boolean handled =
          NativeBindings.pointerDrag(root, x + 24, y + 12, InputConstants.MOUSE_BUTTON_LEFT, 12, 6);
      reflowCapture.addProperty("continuationDragHandled", handled);
      reflowCapture.addProperty("continuationDx", 12);
      reflowCapture.addProperty("continuationDy", 6);
      reflowCapture.addProperty("sameCaptureNoReleaseOrRepress", true);
      require(handled, "Same captured drag refused its post-rebase continuation");
      draw = sample.sequence();
      reflowPhase = 5;
      return false;
    }
    if (reflowPhase == 5) {
      var actual = sample.camera();
      if (same(actual, boundaryCamera)) return false;
      near(actual.yaw(), boundaryCamera.yaw() + 12.0 * 360 / sample.height());
      near(
          actual.pitch(),
          Math.max(-89, Math.min(89, boundaryCamera.pitch() + 6.0 * 360 / sample.height())));
      near(actual.zoom(), boundaryCamera.zoom());
      near(actual.panX(), boundaryCamera.panX());
      near(actual.panY(), boundaryCamera.panY());
      reflowCapture.add("gestureCamera", camera(actual));
      boolean handled = NativeBindings.escape(root);
      reflowCapture.addProperty("escapeHandled", handled);
      require(handled && NativeBindings.screen(mc) == root, "Reflow Escape closed the workspace");
      draw = sample.sequence();
      reflowPhase = 6;
      return false;
    }
    if (!same(sample.camera(), boundaryCamera)) return false;
    NativeBindings.pointerUp(root, x + 24, y + 12, InputConstants.MOUSE_BUTTON_LEFT);
    reflowCapture.add("after", camera(sample.camera()));
    reflowCapture.addProperty("cancelRestored", true);
    reflowCapture.addProperty("complete", true);
    priorGeometry = null;
    layoutAdmission = null;
    reflowPhase = 7;
    return true;
  }

  private JsonObject admission(boolean windowActive) {
    var value = new JsonObject();
    value.addProperty("windowActive", windowActive);
    value.addProperty("rootRetained", NativeBindings.screen(Minecraft.getInstance()) == root);
    value.addProperty("widgetPresent", viewport != null);
    value.addProperty("widgetActive", viewport != null && viewport.active);
    value.addProperty("widgetVisible", viewport != null && viewport.visible);
    value.addProperty("focusedPath", viewport != null && UiProbe.focusedPath(root, viewport));
    value.addProperty("pointerInsideViewport", viewport != null && viewport.isMouseOver(x, y));
    return value;
  }

  private void anchored(GraphicCamera actual, double x, double y, double factor) {
    near(actual.zoom(), Math.max(1.0 / 64, Math.min(64, before.zoom() * factor)));
    near((x - actual.panX()) / actual.zoom(), (x - before.panX()) / before.zoom());
    near((y - actual.panY()) / actual.zoom(), (y - before.panY()) / before.zoom());
    near(actual.yaw(), before.yaw());
    near(actual.pitch(), before.pitch());
  }

  private void advance() {
    releaseDx = 12;
    releaseDy = 6;
    priorGeometry = null;
    layoutAdmission = null;
    rows.add(row);
    step++;
    phase = 0;
  }

  private ClientSettings candidate() {
    return editor.view().snapshot().orElseThrow().inspect().candidate().orElseThrow().value();
  }

  JsonObject report() {
    var value = new JsonObject();
    value.addProperty("location", location);
    value.addProperty("complete", step == ACTIONS.length && reflowPhase == 7 && boundaryPhase == 4);
    value.addProperty("step", step);
    value.addProperty("phase", phase);
    value.addProperty("preparations", preparations);
    value.addProperty("sameEditor", sameEditor);
    value.addProperty("draftUnchanged", draftUnchanged);
    value.addProperty("revisionUnchanged", revisionUnchanged);
    value.add("originalRevision", revision(originalRevision));
    value.add("observedRevision", revision(observedRevision));
    value.addProperty("preparationsUnchanged", preparationsUnchanged);
    value.addProperty("restoredOriginal", step == ACTIONS.length);
    value.add("originalCamera", camera(original));
    value.add("steps", rows);
    value.add("captureBoundary", captureBoundary.deepCopy());
    value.add("reflowCapture", reflowCapture.deepCopy());
    if (nativeAdmission != null) value.add("currentNativeAdmission", nativeAdmission.deepCopy());
    if (row != null) value.add("current", row.deepCopy());
    return value;
  }

  private static JsonObject revision(DraftRevision value) {
    var result = new JsonObject();
    result.addProperty("document", value.document().toString());
    result.addProperty("context", value.context().toString());
    result.addProperty("session", value.session().toString());
    result.addProperty("generation", value.generation());
    result.addProperty("version", value.version());
    result.addProperty("sourceRevision", value.sourceRevision());
    return result;
  }

  private static JsonObject camera(GraphicCamera value) {
    var result = new JsonObject();
    result.addProperty("yaw", value.yaw());
    result.addProperty("pitch", value.pitch());
    result.addProperty("zoom", value.zoom());
    result.addProperty("panX", value.panX());
    result.addProperty("panY", value.panY());
    return result;
  }

  private static boolean same(GraphicCamera a, GraphicCamera b) {
    return Math.abs(a.yaw() - b.yaw()) < 1e-8
        && Math.abs(a.pitch() - b.pitch()) < 1e-8
        && Math.abs(a.zoom() - b.zoom()) < 1e-8
        && Math.abs(a.panX() - b.panX()) < 1e-8
        && Math.abs(a.panY() - b.panY()) < 1e-8;
  }

  private static void near(double actual, double expected) {
    require(
        Double.isFinite(actual) && Math.abs(actual - expected) < 1e-8,
        "Wrong viewport camera transform");
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
