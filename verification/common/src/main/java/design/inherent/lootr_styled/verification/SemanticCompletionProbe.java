package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.*;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.edit.DraftNode;
import design.inherent.reform.minecraft.client.*;
import design.inherent.reform.presentation.graphics.GraphicLimits;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Actual consumer completion over the original field; no substituted source or writer. */
final class SemanticCompletionProbe {
  private FieldPath selected = FieldPath.ROOT.field("models");
  private String caption = "Models";
  private final boolean paired;
  private final JsonArray completedRoles = new JsonArray();
  private static final FieldPath ENABLED = FieldPath.ROOT.field("enabled");
  private static final String PREFIX = "lootr_styled:";
  private static final String CUSTOM = "fixture:retained_id";
  private static final String SOURCE_PREFIX = "lootr_styled_local:completion_fixture";
  private static final String SOURCE_QUERY = "lootr_styled_local:completion_f";
  private static final String SOURCE_TITLE = "Completion source marker";
  private final Screen parent, root;
  private final ClientEditingWorkflow workflow;
  private final Path settings, source, retired;
  private final byte[] saved, sourceBytes;
  private final BasicFileAttributes attributes;
  private final ClientSettings original;
  private JsonArray observations = new JsonArray(), captures = new JsonArray();
  private ClientEditor<ClientSettings> editor;
  private ClientGraphicHost host;
  private CompletableFuture<?> pending;
  private UUID generation;
  private UUID initialGeneration;
  private int sourceReloads;
  private int stage, ticks;
  private int recoveryNavigation;
  private long blurDraw;
  private boolean reloading, complete;
  private boolean offerCaptured, reopenCaptured;
  private int editorIdentityChecks;
  private FrameCapture capture;

  SemanticCompletionProbe(Minecraft mc) throws Exception {
    paired =
        Files.isRegularFile(
            mc.gameDirectory.toPath().resolve(".lootr-styled-semantic-completion-pair"));
    var directory = ClientRuntime.configuration().root();
    settings = directory.resolve("settings.json");
    saved = Files.readAllBytes(settings);
    attributes = Files.readAttributes(settings, BasicFileAttributes.class);
    original = ClientSettings.parse(saved);
    source = directory.resolve("completion_fixture");
    retired = directory.resolve("completion_fixture.retired");
    sourceBytes = Files.readAllBytes(source.resolve("profile.json"));
    if (!mc.gameDirectory.toPath().resolve(".lootr-styled-semantic-completion").toFile().isFile()
        || !Arrays.equals(
            sourceBytes,
            ("{\"format\":1,\"title\":\"" + SOURCE_TITLE + "\"}\n")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8))
        || Files.exists(retired)
        || Files.isSymbolicLink(source))
      throw new IllegalStateException("Completion fixture source custody is invalid");
    generation = generation();
    initialGeneration = generation;
    parent = NativeUi.current();
    workflow = StylePreferences.open(parent);
    root = workflow.screen();
    SemanticProfileAudit.begin();
    NativeUi.open(root);
    pending = WorkflowReveal.document(workflow, StyleSettingsStore.DEFINITION);
  }

  JsonObject tick(Minecraft mc) throws Exception {
    if (++ticks > 900) throw new IllegalStateException("Completion stalled: " + report());
    unchanged();
    switch (stage) {
      case 0 -> {
        if (!pending.isDone()) return null;
        pending.join();
        var actual = workflow.editor(StyleSettingsStore.DEFINITION);
        require(editor == null || actual == editor, "Completion role change replaced the editor");
        editor = actual;
        host =
            workflow.graphics(
                new GraphicLimits(16L << 20, 32L << 20, 16L << 20, 256, 128L << 20), 1);
        NativeBindings.press(UiProbe.button(root, "Show " + caption + " ID"));
        next(1);
      }
      case 1 -> {
        if (!focusInput()) return null;
        input().setValue(PREFIX);
        next(2);
      }
      case 2 -> {
        if (!readyOffer()) return null;
        if (!offerCaptured) {
          if (capture == null) capture = new FrameCapture(root);
          if (!capture.poll(mc, captureName("offer"))) return null;
          captures.add(capture.receipt(captureName("offer")));
          offerCaptured = true;
          capture = null;
        }
        if (!raw(selected).equals(PREFIX)) return null;
        observe("offer does not edit");
        key("key.keyboard.down");
        next(3);
      }
      case 3 -> {
        if (!narration().contains("Default. lootr_styled:default")) return null;
        require(input().getValue().equals(PREFIX), "Highlight edited raw ID");
        observe("highlight only");
        key("key.keyboard.escape");
        next(4);
      }
      case 4 -> {
        require(
            NativeUi.current() == root && input().getValue().equals(PREFIX),
            "Escape changed input or left root");
        if (narration().contains("Profile ID suggestions")) return null;
        observe("dismiss retains raw");
        key("key.keyboard.down");
        next(5);
      }
      case 5 -> {
        if (!readyOffer()) return null;
        if (!narration().contains("Default. lootr_styled:default")) {
          require(++recoveryNavigation <= 3, "Reopened Default suggestion was not reachable");
          key(
              narration().contains("Inherit resource packs. lootr_styled:vanilla")
                  ? "key.keyboard.up"
                  : "key.keyboard.down");
          return null;
        }
        key("key.keyboard.enter");
        next(6);
      }
      case 6 -> {
        if (!raw(selected).equals(selectedOriginalId())
            || !input().getValue().equals(selectedOriginalId())) return null;
        require(
            input().getCursorPosition() == input().getValue().length()
                && input().getHighlighted().isEmpty(),
            "Completion caret or selection is wrong");
        observe("explicit acceptance");
        input().setValue(CUSTOM);
        input().setCursorPosition(7);
        input().setHighlightPos(2);
        next(7);
      }
      case 7 -> {
        if (!narration().contains("No suggestions. You can keep this ID.")) return null;
        require(raw(selected).equals(CUSTOM), "Custom ID was normalized or removed");
        require(
            input().getCursorPosition() == 7
                && input().getHighlighted().equals(CUSTOM.substring(2, 7)),
            "Custom ID selection changed");
        observe("custom raw and selection");
        key("key.keyboard.escape");
        var query =
            UiProbe.children(root).stream()
                .filter(EditBox.class::isInstance)
                .map(EditBox.class::cast)
                .filter(w -> w.getMessage().getString().equals("Search profiles"))
                .findFirst()
                .orElseThrow();
        require(UiProbe.focusControl(root, query), "Cannot blur native input");
        blurDraw = FrameAudit.rootSequence(root);
        next(8);
      }
      case 8 -> {
        if (FrameAudit.rootSequence(root) <= blurDraw) return null;
        require(!UiProbe.focusedPath(root, input()), "Input did not blur");
        require(
            !root.getNarrationMessage().getString().contains("Profile ID suggestions"),
            "Blurred popup is still narrated");
        if (!focusInput()) return null;
        require(
            input().getValue().equals(CUSTOM)
                && input().getCursorPosition() == 7
                && input().getHighlighted().equals(CUSTOM.substring(2, 7)),
            "Blur lost custom buffer/caret/selection");
        observe("blur and refocus");
        input().setValue("bad id");
        input().setCursorPosition(3);
        input().setHighlightPos(1);
        next(9);
      }
      case 9 -> {
        if (!raw(selected).equals("bad id")) return null;
        if (saveButton().isEmpty()) return null;
        require(
            !editor.canSubmit() && !UiProbe.button(root, "Save settings").active,
            "Malformed ID admitted saving");
        require(
            input().getCursorPosition() == 3 && input().getHighlighted().equals("ad"),
            "Malformed input lost selection");
        NativeBindings.press((AbstractButton) editor.form().fieldControl(ENABLED).orElseThrow());
        next(10);
      }
      case 10 -> {
        if (!raw(ENABLED).equals(Boolean.toString(!original.enabled()))) return null;
        if (saveButton().isEmpty()) return null;
        require(
            raw(selected).equals("bad id") && !editor.canSubmit(),
            "Valid sibling lost malformed input or guard");
        if (!focusInput()) return null;
        observe("malformed with valid sibling");
        capture = new FrameCapture(root);
        next(11);
      }
      case 11 -> {
        if (!capture.poll(mc, captureName("invalid"))) return null;
        captures.add(capture.receipt(captureName("invalid")));
        NativeBindings.press(UiProbe.button(root, "Hide " + caption + " ID"));
        next(12);
      }
      case 12 -> {
        require(
            raw(selected).equals("bad id") && !editor.canSubmit(),
            "Hidden malformed ID was repaired implicitly");
        NativeBindings.press(UiProbe.button(root, "Show " + caption + " ID"));
        capture = new FrameCapture(root);
        next(13);
      }
      case 13 -> {
        if (!reopenCaptured) {
          if (!capture.poll(mc, captureName("reopen"))) return null;
          captures.add(capture.receipt(captureName("reopen")));
          reopenCaptured = true;
        }
        if (!focusInput()) return null;
        if (saveButton().isEmpty()) return null;
        require(
            input().getValue().equals("bad id")
                && input().getCursorPosition() == 3
                && input().getHighlighted().equals("ad"),
            "Disclosure lost malformed raw/caret/selection");
        observe("disclosure retains input");
        input().setValue(PREFIX);
        next(14);
      }
      case 14 -> {
        if (!readyOffer()) return null;
        key("key.keyboard.down");
        next(15);
      }
      case 15 -> {
        if (!narration().contains("Default. lootr_styled:default")) return null;
        key("key.keyboard.enter");
        next(16);
      }
      case 16 -> {
        if (!raw(selected).equals(selectedOriginalId())) return null;
        NativeBindings.press((AbstractButton) editor.form().fieldControl(ENABLED).orElseThrow());
        next(17);
      }
      case 17 -> {
        if (!raw(ENABLED).equals(Boolean.toString(original.enabled())) || !editor.canSubmit())
          return null;
        observe("repair restores complete draft");
        input().setValue(SOURCE_QUERY);
        next(18);
      }
      case 18 -> {
        if (!readyOffer()) return null;
        key("key.keyboard.down");
        next(19);
      }
      case 19 -> {
        if (!narration().contains(SOURCE_TITLE + ". " + SOURCE_PREFIX)) return null;
        observe("source offer before withdrawal");
        require(
            Arrays.equals(sourceBytes, Files.readAllBytes(source.resolve("profile.json"))),
            "Generated source changed before withdrawal");
        Files.move(source, retired);
        reloading = true;
        pending = mc.reloadResourcePacks();
        next(20);
      }
      case 20 -> {
        if (!pending.isDone()) return null;
        pending.join();
        if (generation().equals(generation)) return null;
        if (!NativeBindings.unobscured(mc) || !focusInput()) return null;
        generation = generation();
        sourceReloads++;
        reloading = false;
        NativeBindings.key(root, "key.keyboard.enter");
        next(21);
      }
      case 21 -> {
        require(
            input().getValue().equals(SOURCE_QUERY) && raw(selected).equals(SOURCE_QUERY),
            "Stale source acceptance changed raw ID");
        if (narration().contains(SOURCE_TITLE)
            || root.getNarrationMessage().getString().contains(SOURCE_TITLE)) return null;
        observe("withdrawn source cannot accept or narrate old offer");
        require(
            Arrays.equals(sourceBytes, Files.readAllBytes(retired.resolve("profile.json"))),
            "Retired generated source changed");
        Files.move(retired, source);
        reloading = true;
        pending = mc.reloadResourcePacks();
        next(22);
      }
      case 22 -> {
        if (!pending.isDone()) return null;
        pending.join();
        if (generation().equals(generation)) return null;
        if (!NativeBindings.unobscured(mc) || !focusInput()) return null;
        generation = generation();
        sourceReloads++;
        reloading = false;
        if (narration().contains("Reference source changed; refresh its choices")) {
          key("key.keyboard.escape");
          require(
              NativeUi.current() == root && UiProbe.focusedPath(root, input()),
              "Stale completion dismissal left the original input");
        }
        key("key.keyboard.down");
        recoveryNavigation = 0;
        next(23);
      }
      case 23 -> {
        if (!readyOffer()) return null;
        if (!narration().contains(SOURCE_TITLE + ". " + SOURCE_PREFIX)) {
          require(++recoveryNavigation <= 3, "Restored source suggestion was not reachable");
          key("key.keyboard.down");
          return null;
        }
        require(input().getValue().equals(SOURCE_QUERY), "Source restoration edited raw ID");
        observe("explicit recovery after source restoration");
        input().setValue(selectedOriginalId());
        next(24);
      }
      case 24 -> {
        if (!editor.canSubmit()) return null;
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
            "Completion did not restore entire draft");
        require(
            Arrays.equals(sourceBytes, Files.readAllBytes(source.resolve("profile.json")))
                && !Files.exists(retired),
            "Generated source not restored");
        if (paired && caption.equals("Models")) {
          complete = true;
          completedRoles.add(roleReport().deepCopy());
          complete = false;
          selected = FieldPath.ROOT.field("artwork");
          caption = "Artwork";
          observations = new JsonArray();
          captures = new JsonArray();
          initialGeneration = generation;
          sourceReloads = 0;
          recoveryNavigation = 0;
          offerCaptured = false;
          reopenCaptured = false;
          capture = null;
          next(0);
        } else {
          workflow.close();
          NativeUi.open(parent);
          next(25);
        }
      }
      case 25 -> {
        if (host.retainedInput().bytes() != 0
            || host.retainedOutput().bytes() != 0
            || host.nativeOwnership().bytes() != 0) return null;
        require(!workflow.isOpen(), "Completion workflow remains open");
        complete = true;
        if (paired) completedRoles.add(roleReport().deepCopy());
        return report();
      }
      default -> throw new IllegalStateException("Unknown completion phase");
    }
    return null;
  }

  private void unchanged() throws Exception {
    var now = Files.readAttributes(settings, BasicFileAttributes.class);
    require(
        Arrays.equals(saved, Files.readAllBytes(settings))
            && attributes.lastModifiedTime().equals(now.lastModifiedTime())
            && Objects.equals(attributes.fileKey(), now.fileKey()),
        "Completion changed saved settings");
    require(
        reloading || generation().equals(generation),
        "Completion changed resources without explicit reload");
    require(SemanticProfileAudit.count() == 0, "Unactivated ID interaction prepared a preview");
    if (editor != null && workflow.isOpen()) {
      require(
          workflow.editor(StyleSettingsStore.DEFINITION) == editor,
          "Completion replaced its retained editor");
      editorIdentityChecks++;
      require(
          raw(otherField()).equals(otherOriginalId())
              && raw(FieldPath.ROOT.field("freshObjects")).equals(original.fresh().name()),
          "Completion changed an unrelated sibling");
    }
  }

  private String selectedOriginalId() {
    return caption.equals("Models") ? original.models().toString() : original.artwork().toString();
  }

  private FieldPath otherField() {
    return FieldPath.ROOT.field(caption.equals("Models") ? "artwork" : "models");
  }

  private String otherOriginalId() {
    return caption.equals("Models") ? original.artwork().toString() : original.models().toString();
  }

  private String captureName(String suffix) {
    return "semantic-completion"
        + (paired ? "-" + caption.toLowerCase(java.util.Locale.ROOT) : "")
        + "-"
        + suffix;
  }

  private EditBox input() {
    return (EditBox) editor.form().fieldControl(selected).orElseThrow();
  }

  private boolean focusInput() {
    if (!(editor.form().fieldControl(selected).orElse(null) instanceof EditBox widget)
        || !widget.active
        || !widget.visible) return false;
    var ancestor =
        UiProbe.children(root).stream()
            .filter(ScrollFrame.class::isInstance)
            .map(ScrollFrame.class::cast)
            .filter(p -> UiProbe.children(p).contains(widget))
            .findFirst();
    if (ancestor.isEmpty()) return false;
    var panel = ancestor.orElseThrow();
    double x = widget.getX() + widget.getWidth() / 2.0;
    if (!panel.isMouseOver(x, widget.getY() + widget.getHeight() / 2.0)) {
      panel.mouseScrolled(x, root.height / 2.0, 0, widget.getY() > root.height / 2 ? -3 : 3);
      return false;
    }
    return UiProbe.focusControl(root, widget) && UiProbe.focusedPath(root, widget);
  }

  private String narration() {
    return root.getNarrationMessage().getString();
  }

  private java.util.Optional<Button> saveButton() {
    return UiProbe.children(root).stream()
        .filter(Button.class::isInstance)
        .map(Button.class::cast)
        .filter(button -> button.getMessage().getString().equals("Save settings"))
        .findFirst();
  }

  private String raw(FieldPath path) {
    return ((DraftNode.Scalar) editor.view().snapshot().orElseThrow().draft().at(path)).raw();
  }

  private boolean readyOffer() {
    return focusInput() && narration().contains("Choose an ID, or keep typing.");
  }

  private UUID generation() {
    return PreviewProbeAccess.generation(PreviewProbeAccess.activePack());
  }

  private void key(String name) {
    require(NativeBindings.key(root, name), "Native completion key refused: " + name);
  }

  private static void require(boolean value, String message) {
    if (!value) throw new IllegalStateException(message);
  }

  private void next(int value) {
    stage = value;
    ticks = 0;
  }

  int progress() {
    return stage;
  }

  private void observe(String check) {
    require(observations.size() < 32, "Completion observer bound exceeded");
    var item = new JsonObject();
    item.addProperty("check", check);
    item.addProperty("stage", stage);
    item.addProperty("sourceGeneration", generation.toString());
    item.addProperty("raw", input().getValue());
    item.addProperty("draft", raw(selected));
    item.addProperty("caret", input().getCursorPosition());
    item.addProperty("highlighted", input().getHighlighted());
    item.addProperty("focused", UiProbe.focusedPath(root, input()));
    item.addProperty("canSubmit", editor.canSubmit());
    saveButton().ifPresent(button -> item.addProperty("saveActive", button.active));
    item.addProperty("inputNarration", NativeBindings.narration(input()));
    item.addProperty("rootNarration", root.getNarrationMessage().getString());
    observations.add(item);
  }

  JsonObject report() {
    var out = roleReport();
    if (paired) {
      out.addProperty("paired", true);
      out.add("roles", completedRoles);
    }
    return out;
  }

  private JsonObject roleReport() {
    var out = new JsonObject();
    out.addProperty("field", caption.toLowerCase(java.util.Locale.ROOT));
    out.addProperty("sameEditor", editorIdentityChecks > 0);
    out.addProperty("editorIdentityChecks", editorIdentityChecks);
    out.addProperty("stage", stage);
    out.addProperty("complete", complete);
    out.add("observations", observations);
    out.add("captures", captures);
    out.addProperty("providerEntries", SemanticProfileAudit.count());
    out.addProperty("initialGeneration", initialGeneration.toString());
    out.addProperty("sourceReloads", sourceReloads);
    var disclosure = new JsonArray();
    for (var node : UiProbe.children(root))
      if (node instanceof Button button
          && (button.getMessage().getString().equals("Show " + caption + " ID")
              || button.getMessage().getString().equals("Hide " + caption + " ID")))
        disclosure.add(button.getMessage().getString());
    out.add("manualDisclosure", disclosure);
    out.addProperty(
        "sourceRestored",
        Files.isRegularFile(source.resolve("profile.json")) && !Files.exists(retired));
    if (host != null) {
      out.addProperty("retainedInputBytes", host.retainedInput().bytes());
      out.addProperty("retainedOutputBytes", host.retainedOutput().bytes());
      out.addProperty("nativeBytes", host.nativeOwnership().bytes());
    }
    if (workflow.isOpen()
        && editor != null
        && editor.form().fieldControl(selected).orElse(null) instanceof EditBox widget) {
      var current = new JsonObject();
      current.addProperty("class", widget.getClass().getName());
      current.addProperty("raw", widget.getValue());
      current.addProperty("draft", raw(selected));
      current.addProperty("caret", widget.getCursorPosition());
      current.addProperty("highlighted", widget.getHighlighted());
      current.addProperty("active", widget.active);
      current.addProperty("visible", widget.visible);
      current.addProperty("focused", UiProbe.focusedPath(root, widget));
      current.addProperty("mounted", UiProbe.children(root).contains(widget));
      var parents = new JsonArray();
      for (var node : UiProbe.children(root))
        if (node
                instanceof
                net.minecraft.client.gui.components.events.ContainerEventHandler container
            && container.children().contains(widget)) parents.add(node.getClass().getName());
      current.add("parents", parents);
      current.addProperty("x", widget.getX());
      current.addProperty("y", widget.getY());
      current.addProperty("inputNarration", NativeBindings.narration(widget));
      current.addProperty("rootNarration", root.getNarrationMessage().getString());
      out.add("currentInput", current);
    }
    return out;
  }
}
