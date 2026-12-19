package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.ClientRuntime;
import design.inherent.lootr_styled.client.NativeUi;
import design.inherent.lootr_styled.client.StylePreferences;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.minecraft.client.*;
import design.inherent.reform.presentation.graphics.GraphicLimits;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Actual original-owner branches, invalid native input, focused narration, and retirement. */
final class ComposedBranchesProbe {
  private enum Phase {
    INITIAL,
    FIELD,
    EDIT_INVALID,
    INVALID,
    DIFFERENT,
    REPAIRED,
    CHEST_SELECT,
    CHEST_READY,
    CHEST_STILL,
    OPENING,
    OPENED,
    PAUSE_CLICK,
    PAUSED,
    SCRUB_START,
    SCRUB_FIRST,
    SCRUB_SECOND,
    SCRUB_RELEASE,
    ARTWORK_FIELD,
    ARTWORK_INPUT,
    ANIMATED_PAIR,
    ANIMATED_MEDIA,
    ANIMATED_RESTORED,
    LAYOUT_PAUSE,
    LAYOUT_CAPTURE,
    LAYOUT_WIDE,
    LAYOUT_NARROW,
    LAYOUT_RETURN,
    LAYOUT_TINY,
    LAYOUT_TINY_RETURN,
    LIFECYCLE_HIDE,
    LIFECYCLE_REOPEN,
    CLOSED
  }

  private final ClientEditingWorkflow workflow;
  private final ClientGraphicHost host;
  private final Screen parent, root;
  private final Path settings;
  private final byte[] original;
  private final ClientSettings baseline;
  private final UUID generation;
  private final CompletableFuture<?> admission;
  private ClientEditor<ClientSettings> editor;
  private CompletableFuture<?> pending;
  private Phase phase = Phase.INITIAL;
  private FrameCapture capture;
  private String baselineRequest;
  private int ticks;
  private long navigationFrame = -1;
  private final JsonObject result = new JsonObject();
  private final JsonArray frames = new JsonArray();
  private final JsonArray states = new JsonArray();
  private static final FieldPath MODELS = FieldPath.ROOT.field("models");
  private static final FieldPath ARTWORK = FieldPath.ROOT.field("artwork");
  private final boolean animated;
  private long heldPhase, heldDraw;
  private String chestRequest;
  private int subjectNavigation;
  private String scrubRequest;
  private GraphicFramePort scrubPort;
  private String settlingAction;
  private long actionDraw = -1;
  private final JsonArray motion = new JsonArray();
  private final boolean recordMedia;
  private final boolean trapped;
  private final JsonArray mediaFrames = new JsonArray();
  private FrameCapture mediaCapture;
  private JsonObject mediaFrame;
  private long mediaStart, mediaLast;
  private final boolean layoutReview;
  private final boolean scalarTrace;
  private int[] originalWindow;
  private java.util.Map<String, String> layoutRequests;
  private Object layoutCamera;
  private AbstractWidget retainedA, retainedB;
  private final JsonArray layouts = new JsonArray();
  private final boolean lifecycleReview;
  private Object lifecycleCamera;
  private JsonObject lifecycleSubject;
  private GraphicFramePort retiredPort;

  ComposedBranchesProbe(Minecraft mc) throws Exception {
    parent = NativeUi.current();
    settings = ClientRuntime.configuration().root().resolve("settings.json");
    original = Files.readAllBytes(settings);
    baseline = ClientSettings.parse(original);
    if (!baseline.models().equals(ClientSettings.DEFAULTS.models()))
      throw new IllegalStateException("Branch fixture requires applied Default models");
    generation = PreviewProbeAccess.generation(PreviewProbeAccess.activePack());
    animated = Files.exists(mc.gameDirectory.toPath().resolve(".lootr-styled-chest-motion"));
    recordMedia = Files.exists(mc.gameDirectory.toPath().resolve(".lootr-styled-motion-media"));
    layoutReview = Files.exists(mc.gameDirectory.toPath().resolve(".lootr-styled-layout-review"));
    scalarTrace =
        Files.exists(mc.gameDirectory.toPath().resolve(".lootr-styled-scalar-reflow-trace"));
    lifecycleReview =
        Files.exists(mc.gameDirectory.toPath().resolve(".lootr-styled-lifecycle-review"));
    trapped = Files.exists(mc.gameDirectory.toPath().resolve(".lootr-styled-motion-trapped"));
    if (recordMedia && !animated)
      throw new IllegalArgumentException("Motion media requires the original animation journey");
    if (layoutReview) {
      originalWindow = NativeBindings.windowSize(mc);
      NativeBindings.resizeWindow(mc, 1400, 900);
    }
    workflow = StylePreferences.open(parent);
    root = workflow.screen();
    NativeUi.open(root);
    host =
        workflow.graphics(new GraphicLimits(16L << 20, 32L << 20, 16L << 20, 256, 128L << 20), 2);
    admission =
        WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION)
            .thenAccept(value -> editor = value);
    result.addProperty("scope", "original-owner-composed-branches13");
    result.addProperty("appliedGeneration", generation.toString());
    result.addProperty(
        "inputScope",
        "Original Models EditBox responder/focus and native viewport callbacks; no physical keyboard/pointer claim");
    result.add("frames", frames);
    result.add("states", states);
    result.add("motion", motion);
    if (layoutReview) result.add("responsiveLayouts", layouts);
    if (recordMedia) result.add("motionMedia", mediaFrames);
  }

  JsonObject report() {
    return result;
  }

  JsonObject tick(Minecraft mc) throws Exception {
    result.add("membershipResamples", CompositionProbeAccess.resamples());
    result.add("entryEvents", CompositionProbeAccess.entryEvents());
    if (++ticks > (animated ? 1400 : 600))
      throw new IllegalStateException("Composed branches timed out: " + phase + ": " + result);
    if (!admission.isDone()) return null;
    admission.join();
    if (pending != null && !pending.isDone()) return null;
    if (pending != null) {
      pending.join();
      pending = null;
    }
    if (!Arrays.equals(original, Files.readAllBytes(settings))
        || !generation.equals(PreviewProbeAccess.generation(PreviewProbeAccess.activePack())))
      throw new IllegalStateException("Branch preview changed saved settings or applied resources");
    if (phase != Phase.CLOSED
        && (NativeUi.current() != root || workflow.editor(StyleSettingsStore.DEFINITION) != editor))
      throw new IllegalStateException("Branch preview replaced its original root/editor");
    var composition = CompositionProbeAccess.current(host);
    if (composition == null) return null;
    if (phase == Phase.FIELD
        || phase == Phase.EDIT_INVALID
        || phase == Phase.INVALID
        || phase == Phase.DIFFERENT) {
      var trace =
          result.has("inputControllerTrace")
              ? result.getAsJsonArray("inputControllerTrace")
              : new JsonArray();
      var observation = CompositionProbeAccess.draftControllerState();
      observation.addProperty("phase", phase.toString());
      if (trace.isEmpty() || !trace.get(trace.size() - 1).equals(observation))
        trace.add(observation);
      if (trace.size() > 32) trace.remove(0);
      result.add("inputControllerTrace", trace);
    }
    switch (phase) {
      case INITIAL -> {
        var state = state(composition);
        if (!equal(state) || !image(mc, "composition-current")) return null;
        var viewport = widget("A: Current appearance");
        if (NativeBindings.hasTooltip(viewport))
          throw new IllegalStateException("Composed viewport restored duplicate help tooltip");
        if (NativeBindings.shiftDown())
          throw new IllegalStateException("Plain wheel control requires actual released Shift");
        var camera = composition.camera().orElseThrow();
        if (viewport.mouseScrolled(
                viewport.getX() + viewport.getWidth() / 2.0,
                viewport.getY() + viewport.getHeight() / 2.0,
                0,
                1)
            || !camera.equals(composition.camera().orElseThrow()))
          throw new IllegalStateException("Composed viewport consumed or zoomed plain wheel");
        result.addProperty("duplicateTooltipAbsent", true);
        result.addProperty("plainWheelUnconsumedAndCameraUnchanged", true);
        baselineRequest = baseline(state).stamp().orElseThrow().request().toString();
        result.addProperty("appliedRequest", baselineRequest);
        retain("current", state);
        result.addProperty("automaticAppliedA", true);
        result.addProperty("equalCandidateHidden", true);
        var narration = narration("A: Current appearance");
        result.addProperty("initialNarration", narration);
        if (narration.toLowerCase(java.util.Locale.ROOT).contains("same prepared inputs"))
          throw new IllegalStateException("Equal previews retained their redundant explanation");
        result.addProperty("quietEqualNarration", true);
        pending = WorkflowReveal.field(workflow, StyleSettingsStore.DEFINITION, MODELS);
        next(Phase.FIELD);
      }
      case FIELD -> {
        var drawn = FrameAudit.rootSequence(root);
        if (navigationFrame < 0) navigationFrame = drawn;
        var observed = new JsonObject();
        observed.addProperty("rootDraw", drawn);
        observed.addProperty("navigationDraw", navigationFrame);
        var originalControl = editor.form().fieldControl(MODELS);
        observed.addProperty(
            "fieldControl", originalControl.map(v -> v.getClass().getName()).orElse("absent"));
        observed.addProperty("inputActive", input() != null && input().active);
        var controls = new JsonArray();
        for (var control : UiProbe.children(root)) {
          if (!(control instanceof AbstractWidget widget)) continue;
          if (controls.size() >= 96) break;
          var row = new JsonObject();
          row.addProperty("type", widget.getClass().getName());
          row.addProperty("message", widget.getMessage().getString());
          row.addProperty("active", widget.active);
          if (widget.getMessage().getString().contains("ID"))
            row.addProperty("narration", NativeBindings.narration(widget));
          controls.add(row);
        }
        observed.add("controls", controls);
        result.add("fieldAdmission", observed);
        if (drawn - navigationFrame < 4) return null;
        var manual = UiProbe.button(root, "Show Models ID");
        if (!manual.active) return null;
        NativeBindings.press(manual);
        navigationFrame = FrameAudit.rootSequence(root);
        next(Phase.EDIT_INVALID);
      }
      case EDIT_INVALID -> {
        var input = input();
        if (FrameAudit.rootSequence(root) - navigationFrame < 4) return null;
        var admission = new JsonObject();
        admission.addProperty("present", input != null);
        admission.addProperty("mounted", input != null && UiProbe.children(root).contains(input));
        admission.addProperty("visible", input != null && input.visible);
        admission.addProperty("active", input != null && input.active);
        result.add("nativeInputAdmission", admission);
        if (input == null
            || !input.active
            || !input.visible
            || !UiProbe.children(root).contains(input)) return null;
        if (!UiProbe.focusControl(root, input))
          throw new IllegalStateException("Models input cannot receive focus");
        input.setValue("bad id");
        next(Phase.INVALID);
      }
      case INVALID -> {
        if (editor.canSubmit() || input() == null || !input().getValue().equals("bad id"))
          return null;
        var state = state(composition);
        var a = baseline(state);
        var b = candidate(state);
        if (!drawable(a) || b.preparation().host() == ClientGraphicHost.State.READY) return null;
        requireSameBaseline(a);
        if (!image(mc, "composition-invalid")) return null;
        var spoken = narration("A: Current appearance");
        if (!spoken.toLowerCase(java.util.Locale.ROOT).contains("applied"))
          throw new IllegalStateException(
              "Applied viewport role is absent from native narration: " + spoken);
        retain("invalid", state);
        result.addProperty("invalidCandidateKeepsAppliedA", true);
        result.addProperty("appliedNarration", spoken);
        result.addProperty("invalidCandidatePhase", b.preparation().phase().toString());
        editModels(ClientSettings.VANILLA.toString());
        next(Phase.DIFFERENT);
      }
      case DIFFERENT -> {
        var nativeInput = input();
        var inputFact = new JsonObject();
        inputFact.addProperty("value", nativeInput.getValue());
        inputFact.addProperty("focused", nativeInput.isFocused());
        inputFact.addProperty("visible", nativeInput.visible);
        inputFact.addProperty("canSubmit", editor.canSubmit());
        inputFact.addProperty("windowActive", mc.isWindowActive());
        for (String flag : java.util.List.of("pendingWork", "retainedInput", "unsent")) {
          var method = editor.form().getClass().getDeclaredMethod(flag);
          method.setAccessible(true);
          inputFact.addProperty(flag, (boolean) method.invoke(editor.form()));
        }
        for (String name : java.util.List.of("versions", "acceptedVersions", "local")) {
          var field = editor.form().getClass().getDeclaredField(name);
          field.setAccessible(true);
          inputFact.addProperty(name, String.valueOf(field.get(editor.form())));
        }
        result.add("differentNativeInput", inputFact);
        if (!editor.canSubmit()) return null;
        var state = state(composition);
        if (!drawable(baseline(state)) || !drawable(candidate(state))) return null;
        requireSameBaseline(baseline(state));
        if (!image(mc, "composition-selected")) return null;
        var spoken = narration("B: Selected appearance");
        if (!spoken.toLowerCase(java.util.Locale.ROOT).contains("preview"))
          throw new IllegalStateException(
              "Candidate viewport role is absent from native narration: " + spoken);
        retain("different", state);
        result.addProperty("differentCandidateDrawable", true);
        result.addProperty("candidateNarration", spoken);
        editModels(baseline.models().toString());
        next(Phase.REPAIRED);
      }
      case REPAIRED -> {
        if (!editor.canSubmit() || !equal(state(composition)) || !image(mc, "composition-restored"))
          return null;
        requireSameBaseline(baseline(state(composition)));
        retain("restored", state(composition));
        result.addProperty("repairedEqualityRetiresB", true);
        result.addProperty("sameEditorAndSource", true);
        if (animated) next(Phase.CHEST_SELECT);
        else {
          NativeBindings.press(UiProbe.button(root, "Done"));
          next(Phase.CLOSED);
        }
      }
      case CHEST_SELECT -> {
        if (!chooseChest()) return null;
        next(Phase.CHEST_READY);
      }
      case CHEST_READY -> {
        var state = state(composition);
        if (!equal(state) || composition.framePorts().size() != 1 || state.installedPhase() < 0)
          return null;
        var port = composition.framePorts().get("current");
        if (port == null || port.state().submitted() < 0) return null;
        String expectedContainer = trapped ? "TRAPPED_CHEST" : "CHEST";
        String actualContainer =
            CompositionProbeAccess.subjectState().get("container").getAsString();
        if (!expectedContainer.equals(actualContainer))
          throw new IllegalStateException(
              "Native container selection did not reach " + expectedContainer);
        result.addProperty("chestContainer", actualContainer);
        if (!image(mc, "chest-motion-closed")) return null;
        chestRequest = baseline(state).stamp().orElseThrow().request().toString();
        heldPhase = port.state().installed();
        heldDraw = FrameAudit.rootSequence(root);
        observeMotion("initial", composition);
        next(Phase.CHEST_STILL);
      }
      case CHEST_STILL -> {
        if (FrameAudit.rootSequence(root) - heldDraw < 8) return null;
        var port = composition.framePorts().get("current");
        if (port == null || port.state().installed() != heldPhase)
          throw new IllegalStateException("Paused preview advanced while only drawing");
        result.addProperty("pausedPaintDoesNotAdvance", true);
        if (!activate("Play")) return null;
        next(Phase.OPENING);
      }
      case OPENING -> {
        result.add("playbackWait", CompositionProbeAccess.playbackState());
        var sample = CompositionProbeAccess.sample();
        if (sample == null || !sample.playing() || sample.lid() <= .2 || sample.lid() >= .9)
          return null;
        if (!image(mc, "chest-motion-opening")) return null;
        observeMotion("opening", composition);
        next(Phase.OPENED);
      }
      case OPENED -> {
        var sample = CompositionProbeAccess.sample();
        if (sample == null || !sample.playing() || sample.lid() != 1) return null;
        if (!image(mc, "chest-motion-open")) return null;
        observeMotion("open", composition);
        next(Phase.PAUSE_CLICK);
      }
      case PAUSE_CLICK -> {
        if (!activate("Pause")) return null;
        heldDraw = FrameAudit.rootSequence(root);
        heldPhase = -1;
        next(Phase.PAUSED);
      }
      case PAUSED -> {
        result.add("pausedWait", CompositionProbeAccess.playbackState());
        var state = state(composition);
        if (FrameAudit.rootSequence(root) - heldDraw < 6 || state.pendingPhase()) return null;
        var sample = CompositionProbeAccess.sample();
        if (sample == null || sample.playing())
          throw new IllegalStateException("Pause did not hold its requested phase");
        if (heldPhase < 0) {
          heldPhase = state.installedPhase();
          heldDraw = FrameAudit.rootSequence(root);
          return null;
        }
        if (state.installedPhase() != heldPhase)
          throw new IllegalStateException("Paused pose kept submitting replacements");
        observeMotion("paused", composition);
        result.addProperty("nativePlayAndPause", true);
        next(Phase.SCRUB_START);
      }
      case SCRUB_START -> {
        var slider = slider();
        if (!reveal(slider)) return null;
        if (!mc.isWindowActive()) {
          var request = mc.gameDirectory.toPath().resolve(".lootr-styled-review-focus");
          if (!Files.exists(request)) Files.writeString(request, "original-lid-input-ready\n");
          return null;
        }
        if (scalarTrace)
          result.add("scalarGestureTrace", ScalarGestureTrace.arm(root, editor.form(), slider));
        result.add("scrubBeforePress", sliderState(slider));
        if (!NativeBindings.pointerDown(
            root, slider.getX() + slider.getWidth() * .3, slider.getY() + slider.getHeight() / 2.0))
          throw new IllegalStateException("The original lid slider refused its native press");
        result.add("scrubAfterPress", sliderState(slider));
        next(Phase.SCRUB_FIRST);
      }
      case SCRUB_FIRST -> {
        result.add("scrubNextTick", sliderState(slider()));
        var subject = CompositionProbeAccess.subjectState();
        var sample = CompositionProbeAccess.sample();
        var state = state(composition);
        result.add("scrubFirst", subject);
        if (ScalarGestureTrace.cancelled())
          throw new IllegalStateException("Original lid capture cancelled: " + result);
        if (!subject.get("gesture").getAsBoolean()
            || sample == null
            || sample.playing()
            || state.pendingPhase()
            || !drawable(baseline(state))
            || composition.framePorts().get("current") == null) return null;
        scrubRequest = baseline(state).stamp().orElseThrow().request().toString();
        scrubPort = composition.framePorts().get("current");
        var slider = slider();
        if (!NativeBindings.pointerDrag(
            root,
            slider.getX() + slider.getWidth() * .7,
            slider.getY() + slider.getHeight() / 2.0,
            slider.getWidth() * .4,
            0)) throw new IllegalStateException("The original lid slider lost its capture");
        next(Phase.SCRUB_SECOND);
      }
      case SCRUB_SECOND -> {
        var subject = CompositionProbeAccess.subjectState();
        var sample = CompositionProbeAccess.sample();
        var state = state(composition);
        result.add("scrubSecond", subject);
        if (sample == null
            || sample.playing()
            || state.pendingPhase()
            || Math.abs(sample.lid() - subject.get("displayed").getAsFloat()) > .00001
            || !drawable(baseline(state))) return null;
        if (scrubRequest.equals(baseline(state).stamp().orElseThrow().request().toString())
            || !scrubPort.state().closed())
          throw new IllegalStateException(
              "A changed subject proposal retained its stale preparation capability");
        result.addProperty("scrubOldPortRetired", true);
        if (!subject.get("gesture").getAsBoolean()
            || subject.get("accepted").getAsFloat() == subject.get("displayed").getAsFloat())
          throw new IllegalStateException("Lid dragging wrote the accepted subject before release");
        observeMotion("scrub-projected", composition);
        var slider = slider();
        NativeBindings.pointerUp(
            root, slider.getX() + slider.getWidth() * .7, slider.getY() + slider.getHeight() / 2.0);
        next(Phase.SCRUB_RELEASE);
      }
      case SCRUB_RELEASE -> {
        var subject = CompositionProbeAccess.subjectState();
        var state = state(composition);
        if (subject.get("gesture").getAsBoolean()
            || Math.abs(
                    subject.get("accepted").getAsFloat() - subject.get("displayed").getAsFloat())
                > .00001
            || !drawable(baseline(state))
            || composition.framePorts().get("current") == null) return null;
        chestRequest = baseline(state).stamp().orElseThrow().request().toString();
        result.add("scrubReleased", subject);
        result.addProperty("originalProjectedScrub", true);
        if (!activate("Play")) return null;
        pending = WorkflowReveal.field(workflow, StyleSettingsStore.DEFINITION, ARTWORK);
        navigationFrame = FrameAudit.rootSequence(root);
        next(Phase.ARTWORK_FIELD);
      }
      case ARTWORK_FIELD -> {
        if (FrameAudit.rootSequence(root) - navigationFrame < 4) return null;
        NativeBindings.press(UiProbe.button(root, "Show Artwork ID"));
        navigationFrame = FrameAudit.rootSequence(root);
        next(Phase.ARTWORK_INPUT);
      }
      case ARTWORK_INPUT -> {
        if (FrameAudit.rootSequence(root) - navigationFrame < 4) return null;
        editField(ARTWORK, ClientSettings.VANILLA.toString());
        next(Phase.ANIMATED_PAIR);
      }
      case ANIMATED_PAIR -> {
        result.add("pairPlayback", CompositionProbeAccess.playbackState());
        result.add("pairSubject", CompositionProbeAccess.subjectState());
        result.addProperty("pairWindowActive", mc.isWindowActive());
        result.addProperty("pairSample", String.valueOf(CompositionProbeAccess.sample()));
        result.addProperty("pairExpectedAppliedRequest", chestRequest);
        result.addProperty(
            "pairActualAppliedRequest",
            baseline(state(composition))
                .stamp()
                .map(stamp -> stamp.request().toString())
                .orElse("unavailable"));
        var diagnosticPorts = new JsonObject();
        composition
            .framePorts()
            .forEach((key, port) -> diagnosticPorts.addProperty(key, port.state().toString()));
        result.add("pairPorts", diagnosticPorts);
        var state = state(composition);
        var sample = CompositionProbeAccess.sample();
        var ports = composition.framePorts();
        if (ports.size() != 2
            || !drawable(baseline(state))
            || !drawable(candidate(state))
            || state.pendingPhase()
            || sample == null
            || !sample.playing()) return null;
        if (!chestRequest.equals(baseline(state).stamp().orElseThrow().request().toString()))
          throw new IllegalStateException("Editing B replaced the admitted animated A request");
        if (ports.values().stream().anyMatch(p -> p.state().installed() != state.installedPhase()))
          throw new IllegalStateException("A/B installed different application phases");
        if (!image(mc, "chest-motion-pair")) return null;
        long submitted = ports.get("current").state().submitted();
        if (submitted < 0
            || ports.values().stream().anyMatch(p -> p.state().submitted() != submitted))
          throw new IllegalStateException("The paired chest phase was not drawn on both sides");
        result.addProperty("animatedPairDrawn", true);
        observeMotion("animated-pair", composition);
        result.addProperty("animatedPairSharesPhase", true);
        if (recordMedia) {
          mediaStart = System.nanoTime();
          next(Phase.ANIMATED_MEDIA);
          return null;
        }
        if (layoutReview) {
          next(Phase.LAYOUT_PAUSE);
          return null;
        }
        editField(ARTWORK, baseline.artwork().toString());
        next(Phase.ANIMATED_RESTORED);
      }
      case LAYOUT_PAUSE -> {
        if (!activate("Pause")) return null;
        next(Phase.LAYOUT_CAPTURE);
      }
      case LAYOUT_CAPTURE -> {
        if (CompositionProbeAccess.sample().playing() || !reveal(input())) return null;
        if (!UiProbe.focusControl(root, input()))
          throw new IllegalStateException("Original Models input cannot receive layout focus");
        input().setCursorPosition(3);
        layoutRequests = requestIds(composition);
        layoutCamera = composition.camera().orElseThrow();
        retainedA = widget("A: Current appearance");
        retainedB = widget("B: Selected appearance");
        NativeBindings.resizeWindow(mc, 1400, 900);
        navigationFrame = FrameAudit.rootSequence(root);
        next(Phase.LAYOUT_WIDE);
      }
      case LAYOUT_WIDE -> {
        if (FrameAudit.rootSequence(root) - navigationFrame < 6) return null;
        if (!image(mc, "comparison-layout-wide")) return null;
        observeLayout("wide", true, composition);
        NativeBindings.resizeWindow(mc, 600, 700);
        navigationFrame = FrameAudit.rootSequence(root);
        next(Phase.LAYOUT_NARROW);
      }
      case LAYOUT_NARROW -> {
        if (FrameAudit.rootSequence(root) - navigationFrame < 6) return null;
        if (!image(mc, "comparison-layout-narrow")) return null;
        observeLayout("narrow", false, composition);
        NativeBindings.resizeWindow(mc, originalWindow[0], originalWindow[1]);
        navigationFrame = FrameAudit.rootSequence(root);
        next(Phase.LAYOUT_RETURN);
      }
      case LAYOUT_RETURN -> {
        if (FrameAudit.rootSequence(root) - navigationFrame < 6) return null;
        if (!image(mc, "comparison-layout-returned")) return null;
        observeLayout("returned", null, composition);
        result.addProperty("responsiveAppearanceRetained", true);
        NativeBindings.resizeWindow(mc, 360, 700);
        navigationFrame = FrameAudit.rootSequence(root);
        next(Phase.LAYOUT_TINY);
      }
      case LAYOUT_TINY -> {
        if (FrameAudit.rootSequence(root) - navigationFrame < 6) return null;
        var panelField = root.getClass().getDeclaredField("panel");
        panelField.setAccessible(true);
        var panel = panelField.get(root);
        var problemsField = panel.getClass().getDeclaredField("layoutProblems");
        problemsField.setAccessible(true);
        var problems = (java.util.List<?>) problemsField.get(panel);
        var notices = new JsonArray();
        for (var problem : problems) {
          var noticeMethod = problem.getClass().getDeclaredMethod("notice");
          noticeMethod.setAccessible(true);
          var notice = noticeMethod.invoke(problem);
          var labelField = notice.getClass().getDeclaredField("label");
          labelField.setAccessible(true);
          notices.add(((net.minecraft.network.chat.Component) labelField.get(notice)).getString());
        }
        result.add("belowMinimumNotices", notices);
        result.addProperty("belowMinimumWidth", root.width);
        if (notices.isEmpty())
          throw new IllegalStateException("Below-minimum layout did not report its refusal");
        result.addProperty("belowMinimumRefusesWithoutEffects", true);
        NativeBindings.resizeWindow(mc, originalWindow[0], originalWindow[1]);
        navigationFrame = FrameAudit.rootSequence(root);
        next(Phase.LAYOUT_TINY_RETURN);
      }
      case LAYOUT_TINY_RETURN -> {
        if (FrameAudit.rootSequence(root) - navigationFrame < 6) return null;
        editField(ARTWORK, baseline.artwork().toString());
        next(Phase.ANIMATED_RESTORED);
      }
      case ANIMATED_MEDIA -> {
        if (mediaFrames.size() >= 40) {
          result.addProperty("motionMediaComplete", true);
          editField(ARTWORK, baseline.artwork().toString());
          next(Phase.ANIMATED_RESTORED);
          return null;
        }
        if (mediaCapture == null && System.nanoTime() - mediaLast < 100_000_000L) return null;
        String name =
            "chest-motion-live-" + String.format(java.util.Locale.ROOT, "%02d", mediaFrames.size());
        if (mediaCapture == null) {
          mediaFrame = new JsonObject();
          mediaCapture =
              new FrameCapture(
                  root,
                  () -> {
                    mediaFrame.addProperty(
                        "requestedRelativeNanos", System.nanoTime() - mediaStart);
                    var sample = CompositionProbeAccess.sample();
                    if (sample == null || !sample.playing())
                      throw new IllegalStateException(
                          "Motion capture lost active original playback");
                    mediaFrame.addProperty("lid", sample.lid());
                    mediaFrame.addProperty("referenceFrame", sample.frame());
                    var ports = composition.framePorts();
                    if (ports.size() != 2
                        || ports.values().stream().anyMatch(p -> p.state().closed()))
                      throw new IllegalStateException(
                          "Motion capture lost its two original frame ports");
                    long submitted = ports.get("current").state().submitted();
                    if (submitted < 0
                        || ports.values().stream()
                            .anyMatch(p -> p.state().submitted() != submitted))
                      throw new IllegalStateException(
                          "Motion capture lost its shared native draw phase");
                    mediaFrame.addProperty("submittedPhase", submitted);
                    var identities = new JsonObject();
                    ports.forEach(
                        (key, port) -> identities.addProperty(key, port.stamp().toString()));
                    mediaFrame.add("sourceStamps", identities);
                    var bounds = new JsonArray();
                    for (String title :
                        java.util.List.of("A: Current appearance", "B: Selected appearance")) {
                      var w = widget(title);
                      var box = new JsonObject();
                      box.addProperty("title", title);
                      box.addProperty("x", w.getX());
                      box.addProperty("y", w.getY());
                      box.addProperty("width", w.getWidth());
                      box.addProperty("height", w.getHeight());
                      bounds.add(box);
                    }
                    mediaFrame.add("viewports", bounds);
                    mediaFrame.addProperty("screenWidth", root.width);
                    mediaFrame.addProperty("screenHeight", root.height);
                  });
        }
        if (!mediaCapture.poll(mc, name)) return null;
        mediaFrame.add("capture", mediaCapture.receipt(name));
        mediaFrame.addProperty("completedRelativeNanos", System.nanoTime() - mediaStart);
        mediaFrames.add(mediaFrame);
        mediaLast = System.nanoTime();
        mediaCapture = null;
      }
      case ANIMATED_RESTORED -> {
        var state = state(composition);
        if (!equal(state) || composition.framePorts().size() != 1) return null;
        observeMotion("animated-equal", composition);
        result.addProperty("animatedEqualityRetiresB", true);
        result.addProperty("animationComplete", true);
        if (lifecycleReview) {
          lifecycleCamera = composition.camera().orElseThrow();
          lifecycleSubject = CompositionProbeAccess.subjectState();
          retiredPort = composition.framePorts().get("current");
          pending =
              WorkflowReveal.field(
                  workflow, StyleSettingsStore.DEFINITION, FieldPath.ROOT.field("freshObjects"));
          next(Phase.LIFECYCLE_HIDE);
          return null;
        }
        NativeBindings.press(UiProbe.button(root, "Done"));
        next(Phase.CLOSED);
      }
      case LIFECYCLE_HIDE -> {
        if (editor.form().fieldControl(FieldPath.ROOT.field("freshObjects")).isEmpty()) return null;
        if (editor.form().fieldControl(MODELS).isPresent())
          throw new IllegalStateException("Integration retained an Appearance field");
        if (host.nativeOwnership().bytes() != 0
            || host.nativeOwnership().resources() != 0
            || host.retainedInput().bytes() != 0
            || host.retainedInput().resources() != 0
            || host.retainedOutput().bytes() != 0
            || host.retainedOutput().resources() != 0) return null;
        if (!retiredPort.state().closed())
          throw new IllegalStateException("Hiding Appearance retained its changing frame port");
        result.addProperty("hiddenFinalLedgersZero", true);
        result.addProperty("integrationPageRetiredPreview", true);
        pending = WorkflowReveal.field(workflow, StyleSettingsStore.DEFINITION, MODELS);
        next(Phase.LIFECYCLE_REOPEN);
      }
      case LIFECYCLE_REOPEN -> {
        var state = state(composition);
        if (!equal(state)
            || !drawable(baseline(state))
            || composition.camera().isEmpty()
            || !composition.framePorts().containsKey("current")) return null;
        var subject = CompositionProbeAccess.subjectState();
        result.add("subjectBeforeHide", lifecycleSubject);
        result.add("subjectAfterReopen", subject);
        result.addProperty(
            "cameraRetainedAfterReopen",
            lifecycleCamera.equals(composition.camera().orElseThrow()));
        if (!lifecycleCamera.equals(composition.camera().orElseThrow())
            || !lifecycleSubject.equals(subject))
          throw new IllegalStateException(
              "Reopening Appearance lost its original camera or subject");
        if (composition.framePorts().get("current") == retiredPort)
          throw new IllegalStateException("Reopening Appearance reused a retired frame port");
        result.addProperty("hideReopenRetainedOriginalState", true);
        NativeBindings.press(UiProbe.button(root, "Done"));
        next(Phase.CLOSED);
      }
      case CLOSED -> {
        if (workflow.isOpen() || editor.isOpen() || NativeUi.current() != parent) return null;
        if (host.nativeOwnership().bytes() != 0
            || host.nativeOwnership().resources() != 0
            || host.retainedInput().bytes() != 0
            || host.retainedInput().resources() != 0
            || host.retainedOutput().bytes() != 0
            || host.retainedOutput().resources() != 0) return null;
        if (host.releaseFailureCount() != 0)
          throw new IllegalStateException("Uncertain branch resource release");
        result.addProperty("allFinalLedgersZero", true);
        result.addProperty("complete", true);
        result.addProperty("peakNativeBytes", host.nativeOwnership().peakBytes());
        result.addProperty("peakNativeResources", host.nativeOwnership().peakResources());
        result.addProperty("peakInputBytes", host.retainedInput().peakBytes());
        result.addProperty("peakOutputBytes", host.retainedOutput().peakBytes());
        CompositionProbeAccess.clear();
        return result;
      }
    }
    return null;
  }

  private boolean chooseChest() {
    var control =
        UiProbe.children(root).stream()
            .filter(AbstractWidget.class::isInstance)
            .map(AbstractWidget.class::cast)
            .filter(w -> w.getMessage().getString().equals("Container"))
            .findFirst()
            .orElseThrow();
    if (!UiProbe.focusControl(root, control))
      throw new IllegalStateException("Container cannot receive native focus");
    String key =
        subjectNavigation == 0
            ? "key.keyboard.home"
            : subjectNavigation <= (trapped ? 2 : 1) ? "key.keyboard.down" : "key.keyboard.enter";
    if (!NativeBindings.key(root, key))
      throw new IllegalStateException("Container refused its native key");
    return subjectNavigation++ >= (trapped ? 3 : 2);
  }

  private boolean activate(String label) throws Exception {
    var button = UiProbe.button(root, label);
    var field = root.getClass().getDeclaredField("panel");
    field.setAccessible(true);
    var panel = (ScrollFrame) field.get(root);
    var topField = ScrollFrame.class.getDeclaredField("top");
    var bottomField = ScrollFrame.class.getDeclaredField("bottom");
    topField.setAccessible(true);
    bottomField.setAccessible(true);
    int top = topField.getInt(panel), bottom = bottomField.getInt(panel);
    var observed = CompositionProbeAccess.playbackState();
    observed.addProperty("action", label);
    observed.addProperty("active", button.active);
    observed.addProperty("visible", button.visible);
    observed.addProperty("y", button.getY());
    observed.addProperty("height", button.getHeight());
    observed.addProperty("panelTop", top);
    observed.addProperty("panelBottom", bottom);
    observed.addProperty("narration", NativeBindings.narration(button));
    result.add("actionAdmission", observed);
    int direction =
        button.getY() < top + 2 ? 1 : button.getY() + button.getHeight() > bottom - 2 ? -1 : 0;
    if (direction != 0) {
      actionDraw = -1;
      panel.mouseScrolled(
          button.getX() + button.getWidth() / 2.0, (top + bottom) / 2.0, 0, direction);
      return false;
    }
    if (!button.visible) return false;
    if (!label.equals(settlingAction) || actionDraw < 0) {
      settlingAction = label;
      actionDraw = FrameAudit.rootSequence(root);
      return false;
    }
    if (FrameAudit.rootSequence(root) < actionDraw + 2) return false;
    if (!button.active) {
      observed.addProperty(
          "actualReadyPortCount", CompositionProbeAccess.current(host).framePorts().size());
      throw new IllegalStateException("Expected playback action is inactive: " + observed);
    }
    double x = button.getX() + button.getWidth() / 2.0;
    double y = button.getY() + button.getHeight() / 2.0;
    observed.addProperty("pointerDownHandled", NativeBindings.pointerDown(root, x, y));
    observed.addProperty("pointerUpHandled", NativeBindings.pointerUp(root, x, y));
    observed.add("afterDispatch", CompositionProbeAccess.playbackState());
    return true;
  }

  private AbstractWidget slider() {
    return UiProbe.children(root).stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .filter(widget ->
            widget
                .getClass()
                .getName()
                .equals("design.inherent.reform.minecraft.client.ScalarSliderWidget"))
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("The original lid slider is absent"));
  }

  private JsonObject sliderState(AbstractWidget widget) throws Exception {
    var facts = new JsonObject();
    facts.addProperty("identity", System.identityHashCode(widget));
    facts.addProperty("caption", widget.getMessage().getString());
    facts.addProperty("x", widget.getX());
    facts.addProperty("y", widget.getY());
    facts.addProperty("width", widget.getWidth());
    facts.addProperty("height", widget.getHeight());
    facts.addProperty("active", widget.active);
    facts.addProperty("visible", widget.visible);
    facts.addProperty("focused", widget.isFocused());
    facts.addProperty("windowActive", Minecraft.getInstance().isWindowActive());
    facts.addProperty("rootFocused", String.valueOf(root.getFocused()));
    for (var name : java.util.List.of("capture", "input", "pointerBlocked", "rebase")) {
      var field = widget.getClass().getDeclaredField(name);
      field.setAccessible(true);
      facts.addProperty(name, String.valueOf(field.get(widget)));
    }
    facts.add("subject", CompositionProbeAccess.subjectState());
    return facts;
  }

  private boolean reveal(AbstractWidget widget) throws Exception {
    var field = root.getClass().getDeclaredField("panel");
    field.setAccessible(true);
    var panel = (ScrollFrame) field.get(root);
    var a = ScrollFrame.class.getDeclaredField("top");
    a.setAccessible(true);
    var b = ScrollFrame.class.getDeclaredField("bottom");
    b.setAccessible(true);
    int top = a.getInt(panel), bottom = b.getInt(panel);
    int direction =
        widget.getY() < top + 2 ? 1 : widget.getY() + widget.getHeight() > bottom - 2 ? -1 : 0;
    if (direction == 0) return widget.active && widget.visible;
    panel.mouseScrolled(
        widget.getX() + widget.getWidth() / 2.0, (top + bottom) / 2.0, 0, direction);
    return false;
  }

  private void editField(FieldPath path, String text) {
    var control = editor.form().fieldControl(path).orElseThrow();
    if (!(control instanceof EditBox input)
        || !input.visible
        || !input.active
        || !UiProbe.children(root).contains(input)
        || !UiProbe.focusControl(root, input))
      throw new IllegalStateException(
          "The original field is not mounted, visible, active, and focused: " + path);
    input.setValue(text);
  }

  private void observeMotion(String step, PreviewController.Composition<?> composition) {
    var row = new JsonObject();
    var state = state(composition);
    var sample = CompositionProbeAccess.sample();
    row.addProperty("step", step);
    row.addProperty("admittedPhase", state.admittedPhase());
    row.addProperty("installedPhase", state.installedPhase());
    row.addProperty("pending", state.pendingPhase());
    if (sample != null) {
      row.addProperty("frame", sample.frame());
      row.addProperty("blend", sample.blend());
      row.addProperty("lid", sample.lid());
      row.addProperty("playing", sample.playing());
    }
    var ports = new JsonArray();
    composition
        .framePorts()
        .forEach((key, port) -> {
          var p = new JsonObject();
          p.addProperty("key", key);
          p.addProperty("request", port.stamp().request().toString());
          p.addProperty("installed", port.state().installed());
          p.addProperty("submitted", port.state().submitted());
          p.addProperty("closed", port.state().closed());
          ports.add(p);
        });
    row.add("ports", ports);
    var facts = new JsonArray();
    for (var branch : state.branches())
      for (var fact : branch.facts()) {
        var f = new JsonObject();
        f.addProperty("branch", branch.key());
        f.addProperty("id", fact.id().toString());
        f.addProperty("value", fact.value());
        facts.add(f);
      }
    row.add("facts", facts);
    motion.add(row);
  }

  private PreviewCompositionState state(PreviewController.Composition<?> composition) {
    var read = composition.state();
    var denied = read.disclosure().refusal();
    if (denied.isPresent()) throw denied.orElseThrow();
    var value = read.snapshot().value();
    result.addProperty("lastState", value.toString());
    return value;
  }

  private static PreviewCompositionState.Branch baseline(PreviewCompositionState state) {
    return state.branches().stream()
        .filter(b -> b.role() == PreviewBranch.Role.BASELINE)
        .findFirst()
        .orElseThrow();
  }

  private static PreviewCompositionState.Branch candidate(PreviewCompositionState state) {
    return state.branches().stream()
        .filter(b -> b.role() == PreviewBranch.Role.CANDIDATE)
        .findFirst()
        .orElseThrow();
  }

  private static boolean drawable(PreviewCompositionState.Branch b) {
    return b.preparation().host() == ClientGraphicHost.State.READY
        && b.visibility() == PreviewCompositionState.Visibility.DRAWABLE;
  }

  private static boolean equal(PreviewCompositionState s) {
    return drawable(baseline(s))
        && candidate(s).visibility() == PreviewCompositionState.Visibility.EQUAL_HIDDEN;
  }

  private void requireSameBaseline(PreviewCompositionState.Branch branch) {
    if (!baselineRequest.equals(branch.stamp().orElseThrow().request().toString()))
      throw new IllegalStateException("Editing B re-prepared or replaced applied A");
  }

  private void retain(String phase, PreviewCompositionState state) {
    var row = new JsonObject();
    row.addProperty("phase", phase);
    var branches = new JsonArray();
    for (var branch : state.branches()) {
      var item = new JsonObject();
      item.addProperty("key", branch.key());
      item.addProperty("role", branch.role().toString());
      item.addProperty("host", branch.preparation().host().toString());
      item.addProperty("preparation", branch.preparation().phase().toString());
      item.addProperty("visibility", branch.visibility().toString());
      item.addProperty("report", branch.preparation().report().toString());
      branch
          .stamp()
          .ifPresent(stamp -> {
            item.addProperty("kind", stamp.kind().toString());
            item.addProperty("provider", stamp.provider().toString());
            item.addProperty("request", stamp.request().toString());
            item.addProperty("resources", stamp.resources().snapshot().toString());
          });
      branches.add(item);
    }
    row.add("branches", branches);
    states.add(row);
  }

  private void editModels(String value) {
    var control = input();
    if (control == null
        || !control.active
        || !control.visible
        || !UiProbe.children(root).contains(control)
        || !UiProbe.focusControl(root, control))
      throw new IllegalStateException("The original Models input is not mounted and focused");
    control.setValue(value);
  }

  private EditBox input() {
    return editor
        .form()
        .fieldControl(MODELS)
        .filter(EditBox.class::isInstance)
        .map(EditBox.class::cast)
        .orElse(null);
  }

  private AbstractWidget widget(String title) {
    return UiProbe.children(root).stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .filter(w -> w.getMessage().getString().equals(title))
        .findFirst()
        .orElseThrow();
  }

  private String narration(String title) {
    var target = widget(title);
    if (!UiProbe.focusControl(root, target))
      throw new IllegalStateException("Viewport did not receive native focus: " + title);
    return NativeBindings.narration(target);
  }

  private java.util.Map<String, String> requestIds(PreviewController.Composition<?> composition) {
    var result = new java.util.LinkedHashMap<String, String>();
    for (var branch : state(composition).branches())
      result.put(branch.key(), branch.stamp().orElseThrow().request().toString());
    return java.util.Map.copyOf(result);
  }

  private void observeLayout(
      String label, Boolean columns, PreviewController.Composition<?> composition) {
    var a = widget("A: Current appearance");
    var b = widget("B: Selected appearance");
    var models = input();
    var artwork = editor.form().fieldControl(ARTWORK).orElseThrow();
    var row = new JsonObject();
    row.addProperty("name", label);
    row.addProperty("width", root.width);
    row.addProperty("height", root.height);
    for (var entry :
        java.util.Map.of("a", a, "b", b, "models", models, "artwork", artwork).entrySet()) {
      var w = entry.getValue();
      var box = new JsonObject();
      box.addProperty("x", w.getX());
      box.addProperty("y", w.getY());
      box.addProperty("width", w.getWidth());
      box.addProperty("height", w.getHeight());
      row.add(entry.getKey(), box);
    }
    row.addProperty("sameRequests", layoutRequests.equals(requestIds(composition)));
    row.addProperty("sameCamera", layoutCamera.equals(composition.camera().orElseThrow()));
    row.addProperty("sameWidgets", a == retainedA && b == retainedB);
    row.addProperty("focused", models.isFocused());
    row.addProperty("caret", models.getCursorPosition());
    boolean selectorsStacked =
        models.getX() == artwork.getX() && models.getY() + models.getHeight() < artwork.getY();
    row.addProperty("selectorsStacked", selectorsStacked);
    if (Boolean.TRUE.equals(columns)) {
      double selectedWidth = a.getX() - models.getX() - 12;
      double share = selectedWidth / (selectedWidth + a.getWidth());
      row.addProperty("selectionShare", share);
      if (share < .27 || share > .33)
        throw new IllegalStateException(
            "Wide selection/preview share must be approximately30/70: " + row);
    }
    layouts.add(row);
    if (!selectorsStacked)
      throw new IllegalStateException("Models and Artwork must stay vertically ordered: " + row);
    if (a.getHeight() < 195
        || a.getHeight() > 324
        || b.getHeight() < 195
        || b.getHeight() > 324
        || a.getX() != b.getX()
        || a.getY() + a.getHeight() >= b.getY())
      throw new IllegalStateException("75-percent-height A/B must be vertically ordered: " + row);
    if (columns != null
        && (columns
            ? Math.max(models.getX() + models.getWidth(), artwork.getX() + artwork.getWidth())
                > a.getX()
            : a.getY()
                < Math.max(
                    models.getY() + models.getHeight(), artwork.getY() + artwork.getHeight())))
      throw new IllegalStateException(
          "Appearance did not use the expected measured arrangement: " + row);
    if (!row.get("sameRequests").getAsBoolean()
        || !row.get("sameCamera").getAsBoolean()
        || !row.get("sameWidgets").getAsBoolean()
        || !models.isFocused()
        || models.getCursorPosition() != 3)
      throw new IllegalStateException(
          "Responsive layout lost original preview/input ownership: " + row);
  }

  private boolean image(Minecraft mc, String name) throws Exception {
    var widget = widget("A: Current appearance");
    var field = root.getClass().getDeclaredField("panel");
    field.setAccessible(true);
    var panel = (ScrollFrame) field.get(root);
    var topField = ScrollFrame.class.getDeclaredField("top");
    var bottomField = ScrollFrame.class.getDeclaredField("bottom");
    topField.setAccessible(true);
    bottomField.setAccessible(true);
    int top = topField.getInt(panel), bottom = bottomField.getInt(panel);
    int targetTop = widget.getY(), targetBottom = widget.getY() + widget.getHeight();
    AbstractWidget paired = null;
    if (name.equals("chest-motion-pair")) {
      paired = widget("B: Selected appearance");
      targetTop = Math.min(targetTop, paired.getY());
      targetBottom = Math.max(targetBottom, paired.getY() + paired.getHeight());
    }
    if (targetBottom - targetTop > bottom - top)
      throw new IllegalStateException("Requested viewports cannot fit this fixture's page height");
    int direction = targetTop < top ? 1 : targetBottom > bottom ? -1 : 0;
    var scrollField = ScrollFrame.class.getDeclaredField("scrollDistance");
    scrollField.setAccessible(true);
    var trace =
        result.has("imageScrollTrace")
            ? result.getAsJsonArray("imageScrollTrace")
            : new JsonArray();
    result.add("imageScrollTrace", trace);
    var observation = new JsonObject();
    observation.addProperty("phase", phase.toString());
    observation.addProperty("direction", direction);
    observation.addProperty("draw", FrameAudit.rootSequence(root));
    observation.addProperty("rootWidth", root.width);
    observation.addProperty("rootHeight", root.height);
    observation.addProperty("viewportY", widget.getY());
    observation.addProperty("viewportHeight", widget.getHeight());
    observation.addProperty("targetTop", targetTop);
    observation.addProperty("targetBottom", targetBottom);
    if (paired != null) {
      observation.addProperty("pairedY", paired.getY());
      observation.addProperty("pairedHeight", paired.getHeight());
    }
    observation.addProperty("top", top);
    observation.addProperty("bottom", bottom);
    observation.addProperty("scrollBefore", scrollField.getFloat(panel));
    observation.addProperty("focused", String.valueOf(panel.getFocused()));
    observation.addProperty("modelsValue", input().getValue());
    if (direction != 0) {
      boolean handled =
          panel.mouseScrolled(
              widget.getX() + widget.getWidth() / 2.0, (top + bottom) / 2.0, 0, direction);
      observation.addProperty("handled", handled);
      observation.addProperty("scrollAfter", scrollField.getFloat(panel));
    }
    trace.add(observation);
    if (trace.size() > 32) trace.remove(0);
    if (direction != 0) return false;
    if (capture == null) capture = new FrameCapture(root);
    if (!capture.poll(mc, name)) return false;
    frames.add(capture.receipt(name));
    capture = null;
    return true;
  }

  private void next(Phase next) {
    phase = next;
    capture = null;
  }
}
