package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.StylePreferences;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientEditor;
import design.inherent.reform.minecraft.client.ClientUiMount;
import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.FormTarget;
import design.inherent.reform.presentation.ui.UiActionResult;
import design.inherent.reform.presentation.ui.UiInspectionSnapshot;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;

/** Explicit native inspector actions on the original product workspace and targets. */
final class SemanticDeveloperInspectionProbe {
  private static final Pattern PAGE = Pattern.compile("Page (\\d+) of (\\d+)");
  private final Screen root;
  private final ClientEditingWorkflow workflow;
  private final JsonArray observations = new JsonArray();
  private ClientEditor<ClientSettings> editor;
  private ClientUiMount panel;
  private Button stale;
  private FrameCapture image;
  private FrameCapture captureDiagnostic;
  private boolean captureDiagnosticDone;
  private String location;
  private int phase, expectedCalls;
  private boolean homeDone, appearanceDone, profilesDone, ownerDone, complete;
  private long version, reads, discoveries, preparations;
  private Object context;

  SemanticDeveloperInspectionProbe(Screen root, ClientEditingWorkflow workflow) {
    this.root = root;
    this.workflow = workflow;
  }

  void editor(ClientEditor<ClientSettings> original) {
    editor = original;
  }

  boolean home(Minecraft mc) throws Exception {
    if (homeDone) return true;
    if (phase == 3) {
      if (panel.isOpen()) return false;
      homeDone = true;
      phase = 0;
      return true;
    }
    if (phase == 0) {
      location = "unopened-home";
      if (workflow.documents().stream().anyMatch(document -> document.opened()))
        throw new IllegalStateException("Developer entry opened a settings owner");
      expectedCalls = DeveloperInspectionAudit.calls();
      if (expectedCalls != 0)
        throw new IllegalStateException("Opening developer inspection invoked its target");
      image = new FrameCapture(root);
      phase = 1;
    }
    panel = currentPanel();
    if (panel == null || !attached() || !reading().contains("No inspection captured."))
      return false;
    if (phase == 1) {
      calls(expectedCalls);
      if (!image.poll(mc, "semantic-inspector-home-entry")) return false;
      costs();
      pointer("Capture");
      expectedCalls++;
      phase = 2;
      return false;
    }
    if (phase == 2) {
      if (!capturedCall()) return false;
      if (!feedback().contains("No existing component is available")) return false;
      unchangedCosts();
      if (workflow.documents().stream().anyMatch(document -> document.opened()))
        throw new IllegalStateException("Absent inspection created an editor");
      record("absent-target");
      pointer("Close developer inspection");
      phase = 3;
      return false;
    }
    return false;
  }

  boolean appearance(Minecraft mc) throws Exception {
    if (appearanceDone) return true;
    if (!scene(mc, "appearance", false)) return false;
    appearanceDone = true;
    phase = 0;
    return true;
  }

  boolean profiles(Minecraft mc) throws Exception {
    if (profilesDone) return true;
    if (!scene(mc, "profiles", true)) return false;
    profilesDone = true;
    phase = 0;
    return true;
  }

  private boolean scene(Minecraft mc, String name, boolean leaveOpen) throws Exception {
    if (phase == 0) {
      location = name;
      var snapshot = editor.view().snapshot().orElseThrow();
      context = snapshot.context();
      version = snapshot.version();
      expectedCalls = DeveloperInspectionAudit.calls();
      StylePreferences.showDeveloperInspection(workflow);
      image = new FrameCapture(root);
      phase = 1;
      return false;
    }
    sameOwner();
    if (phase == 1 || phase == 8) {
      var current = currentPanel();
      if (current == null) return false;
      panel = current;
      if (!attached() || !reading().contains("No inspection captured.")) return false;
      calls(expectedCalls);
      if (!image.poll(mc, "semantic-inspector-" + name + (phase == 1 ? "-entry" : "-replacement")))
        return false;
      record(phase == 1 ? "show-without-capture" : "replacement-without-capture");
      costs();
      stale = UiProbe.button(root, "Capture");
      pointer("Capture");
      expectedCalls++;
      captureDiagnostic = new FrameCapture(root);
      captureDiagnosticDone = false;
      phase = phase == 1 ? 2 : 9;
      return false;
    }
    if (phase == 2 || phase == 9) {
      if (!captureDiagnosticDone) {
        if (!captureDiagnostic.poll(mc, "semantic-inspector-" + name + "-capture-result-" + phase))
          return false;
        captureDiagnosticDone = true;
      }
      if (!capturedCall() || !reading().contains("Historical metadata;")) return false;
      unchangedCosts();
      if (reading().contains("lootr_styled:") || reading().contains("Search profiles"))
        throw new IllegalStateException("Inspector displayed authored values or captions");
      record(phase == 2 ? "capture" : "fresh-capture-after-replacement");
      if (phase == 9) return true;
      image = new FrameCapture(root);
      phase = 3;
    }
    if (phase == 3) {
      if (!image.poll(mc, "semantic-inspector-" + name)) return false;
      calls(expectedCalls);
      var page = PAGE.matcher(reading());
      if (!page.find()) throw new IllegalStateException("Inspector omitted its page state");
      if (Integer.parseInt(page.group(2)) > 1) {
        pointer("Next page");
        phase = 4;
        return false;
      }
      phase = 5;
    }
    if (phase == 4) {
      var page = PAGE.matcher(reading());
      if (!page.find() || Integer.parseInt(page.group(1)) != 2) return false;
      calls(expectedCalls);
      record("cached-next-page");
      phase = 5;
    }
    if (phase == 5) {
      pointer("Clear capture");
      phase = 6;
      return false;
    }
    if (phase == 6) {
      if (!reading().contains("No inspection captured.")) return false;
      calls(expectedCalls);
      record("clear-without-target-call");
      if (leaveOpen) {
        var old = panel;
        StylePreferences.showDeveloperInspection(workflow);
        if (old.isOpen())
          throw new IllegalStateException("Inspector replacement kept its old mount");
        try {
          NativeBindings.press(stale);
        } catch (PolicyRefusal expected) {
          // The retired callback must not reach the product target.
        }
        calls(expectedCalls);
        image = new FrameCapture(root);
        phase = 8;
      } else {
        pointer("Close developer inspection");
        phase = 7;
      }
      return false;
    }
    if (phase == 7) {
      if (panel.isOpen()) return false;
      calls(expectedCalls);
      record("hide");
      return true;
    }
    return false;
  }

  boolean ownerClosed(Minecraft mc) throws Exception {
    if (ownerDone) return true;
    if (editor.isOpen() || !workflow.isOpen())
      throw new IllegalStateException("Inspector requires original editor retired/workspace open");
    location = "profiles-owner-closed";
    if (phase == 0) {
      image = new FrameCapture(root);
      expectedCalls = DeveloperInspectionAudit.calls();
      phase = 1;
    }
    if (phase == 1) {
      if (!image.poll(mc, "semantic-inspector-owner-closed")) return false;
      calls(expectedCalls);
      if (reading().contains("Historical metadata;"))
        throw new IllegalStateException("Inspector retained readable details after owner close");
      record("details-withdrawn");
      costs();
      pointer("Capture");
      expectedCalls++;
      phase = 2;
      return false;
    }
    if (!capturedCall()) return false;
    if (!feedback().contains("No existing component is available")
        && !feedback().contains("Inspection could not be captured")) return false;
    unchangedCosts();
    if (editor.isOpen()) throw new IllegalStateException("Inspection revived its retired editor");
    record("closed-target-refused");
    ownerDone = true;
    return true;
  }

  void closed() {
    if (panel == null || panel.isOpen())
      throw new IllegalStateException("Workflow close kept the inspector mount alive");
    int before = DeveloperInspectionAudit.calls();
    try {
      NativeBindings.press(stale);
    } catch (PolicyRefusal expected) {
      // An original retired callback remains refused.
    }
    calls(before);
    record("workflow-closed");
    complete = true;
  }

  private ClientUiMount currentPanel() {
    var mounts =
        UiProbe.children(root).stream()
            .filter(ClientUiMount.class::isInstance)
            .map(ClientUiMount.class::cast)
            .filter(ClientUiMount::isOpen)
            .toList();
    if (mounts.size() > 1) throw new IllegalStateException("Duplicate developer inspector mounts");
    return mounts.isEmpty() ? null : mounts.getFirst();
  }

  private String reading() {
    return panel.readingContent().narrationMessage().getString();
  }

  private boolean attached() {
    return panel.inspect(UiInspectionSnapshot.Limits.STANDARD).metadata().locallyAttached();
  }

  private String feedback() {
    return reading()
        + "\n"
        + NativeBindings.narration(panel)
        + "\n"
        + NativeBindings.narration(UiProbe.button(root, "Capture"));
  }

  private void pointer(String label) {
    var button = UiProbe.button(root, label);
    if (!button.active) throw new IllegalStateException("Developer action disabled: " + label);
    double x = button.getX() + button.getWidth() / 2.0;
    double y = button.getY() + button.getHeight() / 2.0;
    if (!NativeBindings.pointerDown(root, x, y))
      throw new IllegalStateException("Developer pointer press unhandled: " + label);
    NativeBindings.pointerUp(root, x, y);
  }

  private boolean capturedCall() {
    int actual = DeveloperInspectionAudit.calls();
    if (actual > expectedCalls) throw new IllegalStateException("Duplicate inspector target call");
    return actual == expectedCalls;
  }

  private void calls(int expected) {
    if (DeveloperInspectionAudit.calls() != expected)
      throw new IllegalStateException("Unexpected inspector target call count");
  }

  private void sameOwner() {
    var snapshot = editor.view().snapshot().orElseThrow();
    if (!context.equals(snapshot.context()) || version != snapshot.version())
      throw new IllegalStateException("Developer inspection changed the original draft");
  }

  private void costs() {
    reads = UiCostAudit.settingsReads();
    discoveries = UiCostAudit.discoveries();
    preparations = UiCostAudit.preparations();
  }

  private void unchangedCosts() {
    if (reads != UiCostAudit.settingsReads()
        || discoveries != UiCostAudit.discoveries()
        || preparations != UiCostAudit.preparations())
      throw new IllegalStateException("Developer capture performed source or provider work");
  }

  private void record(String action) {
    var row = new JsonObject();
    row.addProperty("location", location);
    row.addProperty("action", action);
    row.addProperty("targetCalls", DeveloperInspectionAudit.calls());
    if (panel != null && panel.isOpen()) {
      row.addProperty("reading", reading());
      row.addProperty("nativeParentNarration", NativeBindings.narration(panel));
    }
    observations.add(row);
    if (observations.size() > 32)
      throw new IllegalStateException("Developer observation bound exceeded");
  }

  JsonObject report() {
    var result = new JsonObject();
    result.addProperty("phase", phase);
    result.addProperty("location", location);
    result.addProperty("complete", complete);
    result.addProperty("targetCalls", DeveloperInspectionAudit.calls());
    result.add("targetReturnObservation", DeveloperInspectionAudit.report());
    if (panel != null && panel.isOpen()) {
      result.addProperty("currentReading", reading());
      result.addProperty("currentNativeParentNarration", NativeBindings.narration(panel));
      panel
          .lastAction()
          .ifPresent(
              action -> {
                result.addProperty("lastActionType", action.getClass().getSimpleName());
                if (action instanceof UiActionResult.Refused refused) {
                  var codes = new JsonArray();
                  refused.report().issues().forEach(issue -> codes.add(issue.code()));
                  result.add("lastActionRefusalCodes", codes);
                }
              });
    }
    if (workflow.isOpen())
      result.addProperty(
          "currentDestination",
          workflow.navigation().current().map(Object::toString).orElse("absent"));
    if (editor != null && editor.isOpen()) {
      // A failure-only, separately labelled public lookup distinguishes adapter routing from
      // target attachment. It does not replace the application target or its captured packet.
      var diagnostic = new JsonObject();
      try {
        var existing =
            editor
                .form()
                .componentInspection(
                    new FormTarget.Section("group:selection"),
                    UiInspectionSnapshot.Limits.STANDARD);
        diagnostic.addProperty("existingSection", existing.isPresent());
        if (existing.isPresent()) {
          var metadata = existing.orElseThrow().metadata();
          diagnostic.addProperty("locallyAttached", metadata.locallyAttached());
          diagnostic.addProperty("parts", metadata.parts().size());
          diagnostic.addProperty("controls", metadata.controls().size());
        }
      } catch (PolicyRefusal refused) {
        diagnostic.addProperty("refusalCode", refused.report().issues().getFirst().code());
      } catch (RuntimeException failed) {
        diagnostic.addProperty("errorType", failed.getClass().getName());
      }
      result.add("verificationOnlyIndependentCanonicalLookup", diagnostic);
    }
    result.add("observations", observations);
    return result;
  }
}
