package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.*;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.minecraft.client.*;
import design.inherent.reform.presentation.DestinationId;
import design.inherent.reform.presentation.graphics.GraphicCamera;
import design.inherent.reform.presentation.graphics.GraphicLimits;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Actual product sections, picker gestures, captured inputs, and native domain draws. */
final class SemanticProfilesProbe {
  private final Screen parent, root;
  private final ClientEditingWorkflow workflow;
  private final Path settings;
  private final byte[] originalBytes;
  private final ClientSettings original;
  private final UUID generation;
  private final java.nio.file.attribute.FileTime modified;
  private final JsonArray captures = new JsonArray();
  private final JsonArray gestures = new JsonArray();
  private ClientEditor<ClientSettings> editor;
  private ClientGraphicHost host;
  private FrameCapture capture;
  private int stage, phaseTicks;
  private long drawBaseline;
  private GraphicCamera expectedCamera;
  private java.lang.ref.WeakReference<ClientMeshGraphic> rotatedGraphic =
      new java.lang.ref.WeakReference<>(null);
  private final JsonArray cameraChecks = new JsonArray();
  private final JsonArray rootMouseActions = new JsonArray();
  private final boolean subjectMatrix;
  private final JsonArray subjectChecks = new JsonArray();
  private final JsonArray artworkChecks = new JsonArray();
  private GraphicCamera appearanceCamera;
  private int subjectIndex, containerNavigation;
  private String subjectCapture;
  private boolean matrixComplete;
  private final boolean layoutChecks;
  private final boolean viewportChecks;
  private final boolean keyboardChecks;
  private final boolean cancellationChecks;
  private final boolean journeyChecks;
  private SemanticCameraProbe cameras;
  private SemanticViewportProbe viewportNavigation;
  private final JsonArray viewportNavigations = new JsonArray();
  private final JsonArray cameraJourneys = new JsonArray();
  private final JsonArray pendingReadings = new JsonArray();
  private final java.util.Set<Integer> pendingStages = new java.util.HashSet<>();
  private SemanticCancellationProbe cancellation;
  private boolean auditionCaptured;
  private final JsonArray entryAvailability = new JsonArray();
  private SemanticKeyboardProbe keyboard;
  private final JsonArray keyboards = new JsonArray();
  private SemanticLayoutProbe layout;
  private final JsonArray layouts = new JsonArray();
  private SemanticHeaderProbe header;
  private SemanticScrollbarTrace scrollbarTrace;
  private SemanticInspectionProbe inspection;
  private SemanticDeveloperInspectionProbe developerInspection;
  private boolean appearanceCaptured;
  private final JsonArray publicStates = new JsonArray();
  private final java.util.Set<String> publicStateKeys = new java.util.HashSet<>();
  private FrameCapture auditionStateCapture;
  private boolean auditionStateCaptured;

  private record SubjectCase(String container, String title, boolean looted, boolean opened) {}

  private static final List<SubjectCase> SUBJECTS =
      List.of(
          new SubjectCase("BARREL", "Barrel", false, false),
          new SubjectCase("BARREL", "Barrel", false, true),
          new SubjectCase("BARREL", "Barrel", true, true),
          new SubjectCase("BARREL", "Barrel", true, false),
          new SubjectCase("CHEST", "Chest", true, false),
          new SubjectCase("CHEST", "Chest", true, true),
          new SubjectCase("CHEST", "Chest", false, true),
          new SubjectCase("CHEST", "Chest", false, false),
          new SubjectCase("TRAPPED_CHEST", "Trapped chest", false, false),
          new SubjectCase("TRAPPED_CHEST", "Trapped chest", false, true),
          new SubjectCase("TRAPPED_CHEST", "Trapped chest", true, true),
          new SubjectCase("TRAPPED_CHEST", "Trapped chest", true, false));

  private java.lang.ref.WeakReference<ClientMeshGraphic> lastGraphic =
      new java.lang.ref.WeakReference<>(null);

  SemanticProfilesProbe(Minecraft mc) throws Exception {
    viewportChecks =
        Files.isRegularFile(mc.gameDirectory.toPath().resolve(".lootr-styled-semantic-viewport"));
    layoutChecks =
        Files.isRegularFile(mc.gameDirectory.toPath().resolve(".lootr-styled-semantic-layout"));
    keyboardChecks =
        Files.isRegularFile(mc.gameDirectory.toPath().resolve(".lootr-styled-semantic-keyboard"));
    cancellationChecks =
        Files.isRegularFile(
            mc.gameDirectory.toPath().resolve(".lootr-styled-semantic-cancellation"));
    journeyChecks =
        Files.isRegularFile(mc.gameDirectory.toPath().resolve(".lootr-styled-semantic-journey"));
    subjectMatrix =
        Files.isRegularFile(mc.gameDirectory.toPath().resolve(".lootr-styled-semantic-subjects"));
    settings = ClientRuntime.configuration().root().resolve("settings.json");
    originalBytes = Files.readAllBytes(settings);
    original = ClientSettings.parse(originalBytes);
    modified = Files.getLastModifiedTime(settings);
    generation = PreviewProbeAccess.generation(PreviewProbeAccess.activePack());
    parent = NativeUi.current();
    ProfileSearchAudit.begin();
    boolean developerChecks =
        !layoutChecks
            && !keyboardChecks
            && !cancellationChecks
            && !journeyChecks
            && !subjectMatrix
            && !SemanticScrollbarTrace.enabled(mc);
    if (developerChecks) DeveloperInspectionAudit.begin();
    workflow =
        developerChecks
            ? StylePreferences.openDeveloperInspection(parent)
            : StylePreferences.open(parent);
    root = workflow.screen();
    if (developerChecks) developerInspection = new SemanticDeveloperInspectionProbe(root, workflow);
    ActionHelpAudit.begin(root);
    SemanticProfileAudit.begin();
    if (!developerChecks) NativeUi.open(root);
    if (developerChecks) stage = 200;
    else pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
  }

  JsonObject tick(Minecraft mc) throws Exception {
    if (++phaseTicks > 900)
      throw new IllegalStateException("Semantic fixture stalled: " + report());
    if (!Arrays.equals(originalBytes, Files.readAllBytes(settings))
        || !modified.equals(Files.getLastModifiedTime(settings))
        || !generation.equals(PreviewProbeAccess.generation(PreviewProbeAccess.activePack())))
      throw new IllegalStateException("Semantic preview changed saved settings or resources");
    if (journeyChecks && workflow.isOpen()) {
      String reading = root.getNarrationMessage().getString();
      if (reading.contains("Preview update pending")) {
        if (reading.contains("prepare it again"))
          throw new IllegalStateException(
              "Pending automatic preview demands manual preparation: " + reading);
        if (pendingStages.add(stage)) {
          var row = new JsonObject();
          row.addProperty("stage", stage);
          row.addProperty("reading", reading);
          pendingReadings.add(row);
        }
      }
    }
    switch (stage) {
      case 200 -> {
        if (!developerInspection.home(mc)) return null;
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(0);
      }
      case 0 -> {
        if (!pending.isDone()) return null;
        pending.join();
        editor = workflow.editor(StyleSettingsStore.DEFINITION);
        if (developerInspection != null) developerInspection.editor(editor);
        host =
            workflow.graphics(
                new GraphicLimits(16L << 20, 32L << 20, 16L << 20, 256, 128L << 20), 1);
        if (queries().size() != 2) return null;
        if (SemanticProfileAudit.count() != 0)
          throw new IllegalStateException("Appearance prepared on entry");
        idleCancel("appearance");
        header = new SemanticHeaderProbe(root, workflow, editor);
        inspection = new SemanticInspectionProbe(workflow, editor);
        next(100);
      }
      case 100 -> {
        if (!header.tick(mc)) return null;
        if (SemanticScrollbarTrace.enabled(mc)) {
          scrollbarTrace = new SemanticScrollbarTrace(root, workflow);
          next(130);
          return null;
        }
        if (queries().size() != 2) return null;
        if (!candidate().equals(original))
          throw new IllegalStateException("Header navigation changed the draft");
        if (!inspection.appearance()) return null;
        queries().getFirst().setValue("Vanilla");
        next(1);
      }
      case 130 -> {
        if (!scrollbarTrace.tick(mc)) return null;
        if (queries().size() != 2) return null;
        if (!candidate().equals(original))
          throw new IllegalStateException("Scrollbar trace changed the original draft");
        if (!inspection.appearance()) return null;
        queries().getFirst().setValue("Vanilla");
        next(1);
      }
      case 1 -> {
        if (chooseDown("Vanilla")) next(2);
      }
      case 2 -> {
        if (accept("Vanilla")) next(3);
        else next(1);
      }
      case 3 -> {
        var expected =
            new ClientSettings(
                original.enabled(), ClientSettings.VANILLA, original.artwork(), original.fresh());
        if (!candidate().equals(expected)
            || !UiProbe.button(root, "Rotate left").active
            || !drawn("DRAFT", expected)) return null;
        rotate("Rotate left", -15);
        next(17);
      }
      case 4 -> {
        if (chooseDown("Default")) next(5);
      }
      case 5 -> {
        if (accept("Default")) next(6);
        else next(4);
      }
      case 6 -> {
        if (!candidate().equals(original) || !drawn("DRAFT", original)) return null;
        requireCamera("Appearance replacement");
        appearanceCamera = expectedCamera;
        capture = new FrameCapture(root);
        next(7);
      }
      case 7 -> {
        if (!viewport(mc, "appearance")) return null;
        if (!cameras(mc, "appearance")) return null;
        if (!layout(mc, "appearance")) return null;
        if (!keyboard(mc, "appearance")) return null;
        if (!appearanceCaptured) {
          if (!capture.poll(mc, "semantic-appearance")) return null;
          captures.add(capture.receipt("semantic-appearance"));
          appearanceCaptured = true;
        }
        if (developerInspection != null && !developerInspection.appearance(mc)) return null;
        if (!inspection.beforeHide()) return null;
        navigate(new ClientDestination.Home());
        next(8);
      }
      case 8 -> {
        if (!pending.isDone()) return null;
        pending.join();
        if (!drained()) return null;
        if (SemanticProfileAudit.count() != 2)
          throw new IllegalStateException("Home scheduled another preparation");
        ActionHelpAudit.location("profiles");
        pending =
            WorkflowReveal.view(
                workflow,
                StyleSettingsStore.DEFINITION,
                DestinationId.parse("lootr_styled:profiles_page"));
        next(9);
      }
      case 9 -> {
        if (!pending.isDone()) return null;
        pending.join();
        if (workflow.editor(StyleSettingsStore.DEFINITION) != editor)
          throw new IllegalStateException("Profiles replaced its owner");
        if (queries().size() != 1) return null;
        if (SemanticProfileAudit.count() != 2)
          throw new IllegalStateException("Profiles prepared on entry");
        if (!inspection.profiles()) return null;
        idleCancel("profiles");
        capture = new FrameCapture(root);
        next(109);
      }
      case 109 -> {
        if (!capture.poll(mc, "semantic-profiles-entry")) return null;
        captures.add(capture.receipt("semantic-profiles-entry"));
        queries().getFirst().setValue("Vanilla");
        next(10);
      }
      case 10 -> {
        if (chooseDown("Vanilla")) next(11);
      }
      case 11 -> {
        if (accept("Vanilla")) next(12);
        else next(10);
      }
      case 12 -> {
        observePublicState("audition-models");
        if (auditionStateCapture == null) auditionStateCapture = new FrameCapture(root);
        if (!auditionStateCaptured && auditionStateCapture.poll(mc, "semantic-audition-status")) {
          captures.add(auditionStateCapture.receipt("semantic-audition-status"));
          auditionStateCaptured = true;
        }
        if (!candidate().equals(original))
          throw new IllegalStateException("Profile inspection staged a value");
        var expected =
            new ClientSettings(
                original.enabled(), ClientSettings.VANILLA, original.artwork(), original.fresh());
        if (!UiProbe.button(root, "Rotate right").active || !drawn("AUDITION", expected))
          return null;
        rotate("Rotate right", 15);
        next(18);
      }
      case 13 -> {
        if (!candidate().equals(original))
          throw new IllegalStateException("Audition role changed the draft");
        var expected =
            new ClientSettings(
                original.enabled(), original.models(), ClientSettings.VANILLA, original.fresh());
        if (!drawn("AUDITION", expected)) return null;
        requireCamera("Audition role replacement");
        capture = new FrameCapture(root);
        next(14);
      }
      case 14 -> {
        if (!viewport(mc, "profiles")) return null;
        if (!cameras(mc, "profiles")) return null;
        if (!layout(mc, "profiles")) return null;
        if (!keyboard(mc, "profiles")) return null;
        if (!auditionCaptured) {
          if (!capture.poll(mc, "semantic-audition")) return null;
          captures.add(capture.receipt("semantic-audition"));
          auditionCaptured = true;
        }
        if (cancellationChecks) {
          if (cancellation == null)
            cancellation =
                new SemanticCancellationProbe(
                    root, workflow, host, expectedCamera, this::focusPreview);
          if (!cancellation.tick(mc)) return null;
        }
        if (subjectMatrix) {
          drawBaseline = GraphicDrawAudit.state().rendered();
          mouseAction("Preview my selections");
          next(20);
        } else {
          if (developerInspection != null && !developerInspection.profiles(mc)) return null;
          if (!inspection.beforeClose()) return null;
          inspection.closeOriginalOwner();
          if (developerInspection != null) next(114);
          else {
            workflow.close();
            NativeUi.open(parent);
            next(15);
          }
        }
      }
      case 114 -> {
        if (!developerInspection.ownerClosed(mc)) return null;
        workflow.close();
        NativeUi.open(parent);
        next(15);
      }
      case 15 -> {
        if (!drained()) return null;
        if (SemanticProfileAudit.count() != (subjectMatrix ? 18 : cancellationChecks ? 13 : 4)
            || workflow.isOpen())
          throw new IllegalStateException(
              "Unexpected preparation count or live workflow after close");
        ProfileSearchAudit.end();
        inspection.closed();
        if (developerInspection != null) developerInspection.closed();
        next(16);
        return report();
      }
      case 17 -> {
        if (!cameraRedrawn()) return null;
        if (SemanticProfileAudit.count() != 1)
          throw new IllegalStateException("Appearance rotation prepared another scene");
        requireCamera("Appearance rotation");
        queries().getFirst().setValue("Default");
        next(4);
      }
      case 18 -> {
        if (!cameraRedrawn()) return null;
        if (SemanticProfileAudit.count() != 3)
          throw new IllegalStateException("Audition rotation prepared another scene");
        requireCamera("Audition rotation");
        drawBaseline = GraphicDrawAudit.state().rendered();
        mouseAction("Try for Artwork");
        next(13);
      }
      case 20 -> {
        var wanted = SUBJECTS.get(subjectIndex);
        if (SemanticProfileAudit.count() > 5 + subjectIndex)
          throw new IllegalStateException("Subject gesture scheduled extra preparations");
        if (SemanticProfileAudit.count() < 5 + subjectIndex
            || !SemanticProfileAudit.lastSubject(
                wanted.container(), wanted.looted(), wanted.opened())
            || !drawn("DRAFT", original)) return null;
        var sample = GraphicDrawAudit.lastRendered();
        if (!sample.camera().equals(expectedCamera))
          throw new IllegalStateException("Subject change reset the edited camera");
        var row = new JsonObject();
        row.addProperty("container", wanted.container());
        row.addProperty("looted", wanted.looted());
        row.addProperty("opened", wanted.opened());
        row.addProperty("inputIndex", SemanticProfileAudit.count() - 1);
        row.addProperty("drawSequence", sample.sequence());
        row.addProperty("camera", sample.camera().toString());
        subjectChecks.add(row);
        subjectCapture =
            switch (subjectIndex) {
              case 1 -> "semantic-subject-barrel-open";
              case 5 -> "semantic-subject-chest-open";
              case 9 -> "semantic-subject-trapped-open";
              default -> null;
            };
        if (subjectCapture != null) {
          capture = new FrameCapture(root);
          next(21);
        } else advanceSubject();
      }
      case 21 -> {
        if (!capture.poll(mc, subjectCapture)) return null;
        captures.add(capture.receipt(subjectCapture));
        advanceSubject();
      }
      case 22 -> {
        var wanted = SUBJECTS.get(subjectIndex);
        var list = subjectList();
        if (!UiProbe.focusControl(root, list) || focusedLeaf() != list)
          throw new IllegalStateException("Subject list did not receive current native focus");
        int index = wanted.container().equals("CHEST") ? 1 : 2;
        if (containerNavigation == 0) {
          subjectKey(list, "key.keyboard.home");
          containerNavigation++;
        } else if (containerNavigation <= index) {
          subjectKey(list, "key.keyboard.down");
          containerNavigation++;
        } else {
          if (!NativeBindings.narration(list).contains("Container. " + wanted.title())) return null;
          if (SemanticProfileAudit.count() != 4 + subjectIndex)
            throw new IllegalStateException("Subject navigation prepared before acceptance");
          drawBaseline = GraphicDrawAudit.state().rendered();
          subjectKey(list, "key.keyboard.enter");
          next(20);
        }
      }
      case 23 -> {
        if (!pending.isDone()) return null;
        pending.join();
        if (!drained()) return null;
        if (SemanticProfileAudit.count() != 16)
          throw new IllegalStateException("Home changed matrix preparation count");
        pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
        next(24);
      }
      case 24 -> {
        if (!pending.isDone()) return null;
        pending.join();
        if (queries().size() != 2) return null;
        if (workflow.editor(StyleSettingsStore.DEFINITION) != editor
            || SemanticProfileAudit.count() != 16)
          throw new IllegalStateException(
              "Appearance return replaced owner or replayed preparation");
        expectedCamera = appearanceCamera;
        queries().get(1).setValue("Vanilla");
        next(25);
      }
      case 25 -> {
        if (chooseDown("Vanilla", 1)) next(26);
      }
      case 26 -> {
        if (accept("Vanilla", 1)) next(27);
        else next(25);
      }
      case 27 -> {
        var expected =
            new ClientSettings(
                original.enabled(), original.models(), ClientSettings.VANILLA, original.fresh());
        if (!candidate().equals(expected) || !drawn("DRAFT", expected)) return null;
        recordArtwork("Vanilla", expected);
        capture = new FrameCapture(root);
        next(28);
      }
      case 28 -> {
        if (!capture.poll(mc, "semantic-artwork")) return null;
        captures.add(capture.receipt("semantic-artwork"));
        queries().get(1).setValue("Default");
        next(29);
      }
      case 29 -> {
        if (chooseDown("Default", 1)) next(30);
      }
      case 30 -> {
        if (accept("Default", 1)) next(31);
        else next(29);
      }
      case 31 -> {
        if (!candidate().equals(original) || !drawn("DRAFT", original)) return null;
        recordArtwork("Default", original);
        matrixComplete = true;
        workflow.close();
        NativeUi.open(parent);
        next(15);
      }
      default -> throw new IllegalStateException("Unknown semantic fixture phase");
    }
    return null;
  }

  private void advanceSubject() {
    if (++subjectIndex == SUBJECTS.size()) {
      navigate(new ClientDestination.Home());
      next(23);
      return;
    }
    var before = SUBJECTS.get(subjectIndex - 1);
    var wanted = SUBJECTS.get(subjectIndex);
    if (!before.container().equals(wanted.container())) {
      containerNavigation = 0;
      next(22);
      return;
    }
    String label = before.opened() != wanted.opened() ? "Open" : "Looted";
    var matches =
        UiProbe.children(root).stream()
            .filter(Checkbox.class::isInstance)
            .map(Checkbox.class::cast)
            .filter(widget -> widget.getMessage().getString().equals(label))
            .toList();
    if (matches.size() != 1)
      throw new IllegalStateException("Expected one current subject checkbox: " + label);
    var button = matches.getFirst();
    drawBaseline = GraphicDrawAudit.state().rendered();
    if (!button.active
        || !button.visible
        || !UiProbe.focusControl(root, button)
        || focusedLeaf() != button)
      throw new IllegalStateException("Current native subject toggle refused: " + label);
    observeGesture("subject-toggle:" + label, button);
    if (!NativeBindings.activateFocused(root))
      throw new IllegalStateException("Focused native subject checkbox refused Space: " + label);
    next(20);
  }

  private boolean layout(Minecraft mc, String location) throws Exception {
    if (!layoutChecks) return true;
    if (layout == null || !layout.location().equals(location))
      layout = new SemanticLayoutProbe(mc, root, location, queries(), expectedCamera);
    if (!layout.tick(mc, queries(), profileLists())) return false;
    if (layouts.size() < (location.equals("appearance") ? 1 : 2)) layouts.add(layout.report());
    return true;
  }

  private boolean keyboard(Minecraft mc, String location) throws Exception {
    if (!keyboardChecks) return true;
    if (keyboard == null || !keyboard.location().equals(location))
      keyboard = new SemanticKeyboardProbe(root, workflow, location, expectedCamera);
    if (!keyboard.tick(mc)) return false;
    if (keyboards.size() < (location.equals("appearance") ? 1 : 2))
      keyboards.add(keyboard.report());
    return true;
  }

  private boolean cameras(Minecraft mc, String location) throws Exception {
    if (!journeyChecks) return true;
    if (cameras == null || !cameras.location().equals(location))
      cameras =
          new SemanticCameraProbe(root, workflow, location, expectedCamera, this::focusPreview);
    if (!cameras.tick(mc)) return false;
    if (cameraJourneys.size() < (location.equals("appearance") ? 1 : 2))
      cameraJourneys.add(cameras.report());
    return true;
  }

  private boolean viewport(Minecraft mc, String location) throws Exception {
    if (!viewportChecks) return true;
    if (viewportNavigation == null || !viewportNavigation.location().equals(location))
      viewportNavigation =
          new SemanticViewportProbe(root, workflow, location, expectedCamera, this::focusPreview);
    if (!viewportNavigation.tick(mc)) return false;
    if (viewportNavigations.size() < (location.equals("appearance") ? 1 : 2))
      viewportNavigations.add(viewportNavigation.report());
    return true;
  }

  private void idleCancel(String location) {
    ActionHelpAudit.entry(location, root);
    if (!cancellationChecks) return;
    var button = UiProbe.button(root, "Cancel preparation");
    if (button.active) throw new IllegalStateException("Unprepared " + location + " allows Cancel");
    var row = new JsonObject();
    row.addProperty("location", location);
    row.addProperty("cancelDisabled", true);
    row.addProperty("providerEntries", SemanticProfileAudit.count());
    row.addProperty("reading", root.getNarrationMessage().getString());
    entryAvailability.add(row);
  }

  private AbstractWidget subjectList() {
    return UiProbe.children(root).stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .filter(widget -> widget.getMessage().getString().equals("Container"))
        .findFirst()
        .orElseThrow();
  }

  private void subjectKey(AbstractWidget widget, String name) {
    observeGesture("subject:" + name, widget);
    if (!NativeBindings.key(root, name))
      throw new IllegalStateException("Native subject list refused " + name);
  }

  private void recordArtwork(String choice, ClientSettings expected) {
    if (!GraphicDrawAudit.lastRendered().camera().equals(expectedCamera))
      throw new IllegalStateException("Artwork acceptance reset Appearance camera");
    if (SemanticProfileAudit.count() != (choice.equals("Vanilla") ? 17 : 18))
      throw new IllegalStateException("Artwork acceptance scheduled extra preparations");
    var row = new JsonObject();
    row.addProperty("choice", choice);
    row.addProperty("models", expected.models().toString());
    row.addProperty("artwork", expected.artwork().toString());
    row.addProperty("inputIndex", SemanticProfileAudit.count() - 1);
    row.addProperty("drawSequence", GraphicDrawAudit.lastRendered().sequence());
    row.addProperty("camera", expectedCamera.toString());
    artworkChecks.add(row);
  }

  private CompletableFuture<?> pending;

  private ClientSettings candidate() {
    return editor.view().snapshot().orElseThrow().inspect().candidate().orElseThrow().value();
  }

  private List<EditBox> queries() {
    return visualOrder(
        UiProbe.children(root).stream()
            .filter(EditBox.class::isInstance)
            .map(EditBox.class::cast)
            .filter(value -> value.getMessage().getString().equals("Search profiles"))
            .toList());
  }

  private List<AbstractWidget> profileLists() {
    return visualOrder(
        UiProbe.children(root).stream()
            .filter(AbstractWidget.class::isInstance)
            .map(AbstractWidget.class::cast)
            .filter(value -> value.getMessage().getString().equals("Available profiles"))
            .toList());
  }

  private static <W extends AbstractWidget> List<W> visualOrder(List<W> values) {
    var result = new java.util.ArrayList<>(values);
    boolean columns =
        values.stream().mapToInt(AbstractWidget::getX).max().orElse(0)
                - values.stream().mapToInt(AbstractWidget::getX).min().orElse(0)
            > 32;
    result.sort(
        (a, b) ->
            columns ? Integer.compare(a.getX(), b.getX()) : Integer.compare(a.getY(), b.getY()));
    return List.copyOf(result);
  }

  private net.minecraft.client.gui.components.events.GuiEventListener focusedLeaf() {
    net.minecraft.client.gui.components.events.GuiEventListener current = root;
    while (current
        instanceof net.minecraft.client.gui.components.events.ContainerEventHandler parent) {
      var child = parent.getFocused();
      if (child == null || child == current) break;
      current = child;
    }
    return current;
  }

  private boolean chooseDown(String title) {
    return chooseDown(title, 0);
  }

  private boolean chooseDown(String title, int index) {
    var lists = profileLists();
    if (index >= lists.size()) return false;
    var target = lists.get(index);
    if (!target.active || !target.visible) return false;
    if (!UiProbe.focusControl(root, target) || focusedLeaf() != target)
      throw new IllegalStateException("Native list is not the actual dispatched focus leaf");
    observeGesture("down", target);
    if (!NativeBindings.key(root, "key.keyboard.down"))
      throw new IllegalStateException("Native list did not accept Down");
    return true;
  }

  private boolean accept(String title) {
    return accept(title, 0);
  }

  private boolean accept(String title, int index) {
    var target = profileLists().get(index);
    if (focusedLeaf() != target
        || !NativeBindings.narration(target).contains("Available profiles. " + title)) return false;
    observeGesture("enter", target);
    drawBaseline = GraphicDrawAudit.state().rendered();
    if (!NativeBindings.key(root, "key.keyboard.enter"))
      throw new IllegalStateException("Native list did not accept Enter");
    return true;
  }

  private void observeGesture(String kind, AbstractWidget target) {
    if (gestures.size() >= 64)
      throw new IllegalStateException("Semantic gesture observer exceeded bound");
    var row = new JsonObject();
    row.addProperty("stage", stage);
    row.addProperty("nanos", System.nanoTime());
    row.addProperty("gesture", kind);
    row.addProperty("widgetClass", target.getClass().getName());
    row.addProperty(
        "screenClass", NativeBindings.screen(Minecraft.getInstance()).getClass().getName());
    row.addProperty("active", target.active);
    row.addProperty("visible", target.visible);
    row.addProperty("x", target.getX());
    row.addProperty("y", target.getY());
    row.addProperty("actualFocusLeaf", focusedLeaf() == target);
    row.addProperty("narration", NativeBindings.narration(target));
    var inputs = new JsonArray();
    for (var query : queries()) {
      var item = new JsonObject();
      item.addProperty("x", query.getX());
      item.addProperty("y", query.getY());
      item.addProperty("text", query.getValue());
      inputs.add(item);
    }
    row.add("queries", inputs);
    row.addProperty("modelsBefore", candidate().models().toString());
    row.addProperty("artworkBefore", candidate().artwork().toString());
    gestures.add(row);
  }

  private void observePublicState(String phase) {
    var row = new JsonObject();
    row.addProperty("phase", phase);
    row.addProperty("stage", stage);
    String reading = root.getNarrationMessage().getString();
    if (reading.length() > 16384)
      throw new IllegalStateException("Public reading observation exceeded bound");
    row.addProperty("reading", reading);
    row.addProperty("canSubmit", editor.canSubmit());
    var controls = new JsonArray();
    for (var label :
        List.of("Prepare preview", "Cancel preparation", "Rotate right", "Select for Models")) {
      var button = UiProbe.button(root, label);
      var control = new JsonObject();
      control.addProperty("label", label);
      control.addProperty("active", button.active);
      control.addProperty("visible", button.visible);
      control.addProperty("narration", NativeBindings.narration(button));
      controls.add(control);
    }
    row.add("controls", controls);
    String key = row.toString();
    if (!publicStateKeys.add(key)) return;
    if (publicStates.size() >= 32)
      throw new IllegalStateException("Public state observation exceeded bound");
    row.addProperty("nanos", System.nanoTime());
    row.addProperty("rootDraw", FrameAudit.rootSequence(root));
    row.addProperty("providerInputs", SemanticProfileAudit.count());
    publicStates.add(row);
  }

  private boolean drawn(String basis, ClientSettings expected) {
    if (!focusPreview()) return false;
    if (!SemanticProfileAudit.last(basis, expected)
        || GraphicDrawAudit.state().rendered() <= drawBaseline
        || host.retainedOutput().bytes() == 0) return false;
    var graphic = GraphicDrawAudit.lastRendered().graphic().get();
    if (graphic == null || graphic == lastGraphic.get()) return false;
    lastGraphic = new java.lang.ref.WeakReference<>(graphic);
    return true;
  }

  private boolean focusPreview() {
    var viewport =
        UiProbe.children(root).stream()
            .filter(AbstractWidget.class::isInstance)
            .map(AbstractWidget.class::cast)
            .filter(
                value ->
                    value
                        .getMessage()
                        .getString()
                        .equals(
                            stage < 8 || stage == 17 || stage >= 23
                                ? "Appearance preview"
                                : "Profile preview"))
            .findFirst();
    if (viewport.isEmpty()) return false;
    var widget = viewport.orElseThrow();
    UiProbe.focusControl(root, widget);
    var panel =
        UiProbe.children(root).stream()
            .filter(ScrollFrame.class::isInstance)
            .map(ScrollFrame.class::cast)
            .filter(value -> value.children().contains(widget))
            .findFirst()
            .orElseThrow();
    double x = widget.getX() + widget.getWidth() / 2.0;
    if (!panel.isMouseOver(x, widget.getY() + widget.getHeight() / 2.0)) {
      // The navigation modifier gives the child its own wheel. Reveal via the parent's gutter.
      double revealX = x;
      if (viewportChecks) {
        int low = 0, high = (int) x;
        if (!panel.isMouseOver(high, root.height / 2.0))
          throw new IllegalStateException("Viewport reveal has no admitted parent hit");
        while (low < high) {
          int middle = low + (high - low) / 2;
          if (panel.isMouseOver(middle, root.height / 2.0)) high = middle;
          else low = middle + 1;
        }
        revealX = low + 1;
        if (widget.isMouseOver(revealX, root.height / 2.0))
          throw new IllegalStateException("Viewport reveal has no parent gutter");
      }
      panel.mouseScrolled(revealX, root.height / 2.0, 0, -4);
      return false;
    }
    return true;
  }

  private boolean drained() {
    return host.retainedInput().bytes() == 0
        && host.retainedOutput().bytes() == 0
        && host.nativeOwnership().bytes() == 0;
  }

  private void mouseAction(String label) {
    var control = UiProbe.button(root, label);
    if (!control.active || !control.visible || !UiProbe.focusControl(root, control))
      throw new IllegalStateException("Current native action unavailable: " + label);
    double x = control.getX() + control.getWidth() / 2.0;
    double y = control.getY() + control.getHeight() / 2.0;
    var row = new JsonObject();
    row.addProperty("label", label);
    row.addProperty("x", x);
    row.addProperty("y", y);
    row.addProperty("attachedBefore", UiProbe.children(root).contains(control));
    boolean handled = NativeBindings.pointerDown(root, x, y);
    row.addProperty("downHandled", handled);
    row.addProperty("upHandled", NativeBindings.pointerUp(root, x, y));
    rootMouseActions.add(row);
    if (!handled) throw new IllegalStateException("Root mouse action refused: " + label);
  }

  private void rotate(String label, double yaw) {
    var sample = GraphicDrawAudit.lastRendered();
    var camera = sample.camera();
    expectedCamera =
        new GraphicCamera(
            camera.yaw() + yaw, camera.pitch(), camera.zoom(), camera.panX(), camera.panY());
    rotatedGraphic = sample.graphic();
    drawBaseline = sample.sequence();
    var control = UiProbe.button(root, label);
    if (!control.active
        || !UiProbe.focusControl(root, control)
        || focusedLeaf() != control
        || !NativeBindings.activateFocused(root))
      throw new IllegalStateException("Current native camera control refused: " + label);
    focusPreview();
  }

  private boolean cameraRedrawn() {
    if (!focusPreview()) return false;
    var sample = GraphicDrawAudit.lastRendered();
    return sample.sequence() > drawBaseline
        && rotatedGraphic.get() != null
        && sample.graphic().get() == rotatedGraphic.get()
        && sample.camera().equals(expectedCamera);
  }

  private void requireCamera(String check) {
    var actual = GraphicDrawAudit.lastRendered().camera();
    if (!actual.equals(expectedCamera))
      throw new IllegalStateException(check + " reset the edited camera: " + actual);
    var row = new JsonObject();
    row.addProperty("check", check);
    row.addProperty("yaw", actual.yaw());
    row.addProperty("pitch", actual.pitch());
    row.addProperty("zoom", actual.zoom());
    row.addProperty("panX", actual.panX());
    row.addProperty("panY", actual.panY());
    cameraChecks.add(row);
  }

  private void navigate(ClientDestination target) {
    var attempt = workflow.navigation().open(target);
    pending =
        attempt
            .completion()
            .thenApply(
                result -> {
                  if (!result.id().equals(attempt.id())
                      || result.outcome() != NavigationAttempt.Outcome.REVEALED)
                    throw new IllegalStateException(
                        "Semantic navigation did not reveal: " + result);
                  return result;
                })
            .toCompletableFuture();
  }

  private void next(int value) {
    stage = value;
    phaseTicks = 0;
  }

  String progress() {
    return Integer.toString(stage);
  }

  JsonObject report() {
    var result = new JsonObject();
    result.addProperty("stage", stage);
    result.addProperty("complete", stage == 16);
    result.add("capturedInputs", SemanticProfileAudit.report());
    result.add("captures", captures);
    result.add("gestures", gestures);
    result.add("cameraChecks", cameraChecks);
    result.add("rootMouseActions", rootMouseActions);
    if (viewportChecks) {
      result.add("viewportNavigation", viewportNavigations);
      if (viewportNavigation != null)
        result.add("currentViewportNavigation", viewportNavigation.report());
    }
    result.add("publicStates", publicStates);
    result.add("actionHelp", ActionHelpAudit.report());
    result.add("profileSearch", ProfileSearchAudit.report());
    if (header != null) result.add("header", header.report());
    if (scrollbarTrace != null) result.add("scrollbarTrace", scrollbarTrace.report());
    if (inspection != null) result.add("componentInspection", inspection.report());
    if (developerInspection != null)
      result.add("developerInspection", developerInspection.report());
    if (journeyChecks) {
      result.add("cameraJourneys", cameraJourneys);
      result.add("pendingReadings", pendingReadings);
      if (cameras != null) result.add("currentCameraJourney", cameras.report());
    }
    if (cancellationChecks) result.add("entryAvailability", entryAvailability);
    if (cancellation != null) result.add("cancellation", cancellation.report());
    if (keyboardChecks) {
      result.add("keyboard", keyboards);
      if (keyboard != null) result.add("currentKeyboard", keyboard.report());
    }
    if (layoutChecks) {
      result.add("layouts", layouts);
      if (layout != null) result.add("currentLayout", layout.report());
    }
    if (subjectMatrix) {
      var matrix = new JsonObject();
      matrix.addProperty("complete", matrixComplete);
      matrix.add("subjects", subjectChecks);
      matrix.add("artwork", artworkChecks);
      matrix.addProperty(
          "camera",
          subjectChecks.isEmpty()
              ? ""
              : subjectChecks.get(0).getAsJsonObject().get("camera").getAsString());
      result.add("subjectMatrix", matrix);
    }

    if (expectedCamera != null) {
      var sample = GraphicDrawAudit.lastRendered();
      var diagnostic = new JsonObject();
      diagnostic.addProperty("expected", expectedCamera.toString());
      diagnostic.addProperty("lastDrawn", sample.camera().toString());
      diagnostic.addProperty("drawBaseline", drawBaseline);
      diagnostic.addProperty("lastDrawSequence", sample.sequence());
      diagnostic.addProperty("sameGraphic", sample.graphic().get() == rotatedGraphic.get());
      result.add("cameraObservation", diagnostic);
    }
    if (host != null) {
      result.addProperty("retainedInputBytes", host.retainedInput().bytes());
      result.addProperty("retainedOutputBytes", host.retainedOutput().bytes());
      result.addProperty("nativeBytes", host.nativeOwnership().bytes());
    }
    var labels = new JsonArray();
    UiProbe.children(root).stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .forEach(value -> labels.add(value.getMessage().getString()));
    result.add("controlLabels", labels);
    return result;
  }
}
