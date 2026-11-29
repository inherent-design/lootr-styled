package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.minecraft.client.*;
import design.inherent.reform.presentation.graphics.GraphicCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.screens.Screen;

/** Real semantic controls and the original domain worker, with an explicit entered-work gate. */
final class SemanticCancellationProbe {
  private final Screen root;
  private final ClientEditingWorkflow workflow;
  private final ClientGraphicHost host;
  private final ClientEditor<ClientSettings> editor;
  private final ClientSettings draft;
  private final GraphicCamera camera;
  private final java.util.function.BooleanSupplier reveal;
  private final JsonArray rows = new JsonArray();
  private JsonObject row;
  private ProductionPreparationAudit.Entry entered, queued, recovery;
  private PreviewWorkerGate.Hold hold;
  private FrameCapture capture;
  private int phase, basis, providerBaseline, requestsBaseline;
  private long quietSince, drawBaseline, heldBytes;

  SemanticCancellationProbe(
      Screen root,
      ClientEditingWorkflow workflow,
      ClientGraphicHost host,
      GraphicCamera camera,
      java.util.function.BooleanSupplier reveal) {
    this.root = root;
    this.workflow = workflow;
    this.host = host;
    this.camera = camera;
    this.reveal = reveal;
    editor = workflow.editor(StyleSettingsStore.DEFINITION);
    draft = candidate();
    ProductionPreparationAudit.begin();
  }

  boolean tick(Minecraft mc) throws Exception {
    require(
        editor == workflow.editor(StyleSettingsStore.DEFINITION), "Cancellation changed editor");
    require(candidate().equals(draft), "Cancellation changed complete draft");
    switch (phase) {
      case 0 -> {
        require(!cancelActive(), "READY preview allows Cancel");
        require(GraphicDrawAudit.lastRendered().camera().equals(camera), "Ready camera changed");
        row = new JsonObject();
        row.addProperty("basis", basis == 0 ? "AUDITION" : "DRAFT");
        rows.add(row);
        providerBaseline = SemanticProfileAudit.count();
        requestsBaseline = ProductionPreparationAudit.requests();
        toggle();
        phase = 1;
      }
      case 1 -> {
        require(
            SemanticProfileAudit.count() == providerBaseline,
            "Pending cancellation reached provider before observation");
        if (!cancelActive()) return false;
        String reading = root.getNarrationMessage().getString();
        require(reading.contains("Preview update pending"), "Pending feedback missing: " + reading);
        row.addProperty("pendingFeedback", true);
        press("Cancel preparation");
        quietSince = System.nanoTime();
        phase = 2;
      }
      case 2 -> {
        require(!cancelActive(), "Cancelled pending demand still allows Cancel");
        require(
            ProductionPreparationAudit.requests() == requestsBaseline
                && SemanticProfileAudit.count() == providerBaseline,
            "Cancelled debounce entered provider");
        if (System.nanoTime() - quietSince < 260_000_000L) return false;
        row.addProperty("pendingQuietMillis", (System.nanoTime() - quietSince) / 1_000_000.0);
        row.addProperty("pendingNoEntry", true);
        hold = ProductionPreparationAudit.arm();
        drawBaseline = GraphicDrawAudit.state().rendered();
        entered = prepare();
        phase = 3;
      }
      case 3 -> {
        if (!hold.entered) return false;
        held();
        queued = prepare();
        require(queued.view() == entered.view(), "Queued replacement changed actual view");
        require(
            queued.view().snapshot().state() == ClientGraphicHost.State.QUEUED,
            "Replacement did not enter actual queue");
        require(
            !queued.attempt().completion().toCompletableFuture().isDone(),
            "Queued work already terminal");
        require(SemanticProfileAudit.count() == providerBaseline + 1, "Queued work entered domain");
        row.addProperty("queuedBeforeCancel", true);
        phase = 4;
      }
      case 4 -> {
        if (!cancelActive()) return false;
        press("Cancel preparation");
        phase = 5;
      }
      case 5 -> {
        if (!queued.attempt().completion().toCompletableFuture().isDone()) return false;
        var outcome = queued.attempt().completion().toCompletableFuture().join();
        require(
            outcome.state() == ClientGraphicHost.State.CANCELLED,
            "Explicit queued cancel returned " + outcome.state());
        held();
        require(!cancelActive(), "Cancelled queue still allows Cancel while predecessor drains");
        require(
            SemanticProfileAudit.count() == providerBaseline + 1,
            "Cancelled queued provider entered");
        row.addProperty("queuedOutcome", outcome.state().name());
        row.addProperty("oldInputChargedUntilDrain", heldBytes);
        row.addProperty("queuedNoEntry", true);
        capture = new FrameCapture(root);
        phase = 6;
      }
      case 6 -> {
        held();
        String name = "semantic-cancel-" + basis + "-queued";
        if (!capture.poll(mc, name)) return false;
        row.add("queuedCapture", capture.receipt(name));
        hold.release();
        phase = 7;
      }
      case 7 -> {
        if (!settled(entered)) return false;
        if (!cancelledFeedback()) return false;
        require(
            SemanticProfileAudit.count() == providerBaseline + 1, "Old queue revived after drain");
        require(GraphicDrawAudit.state().rendered() == drawBaseline, "Cancelled result drew late");
        row.addProperty("queuedDrainZero", true);
        recovery = prepare();
        phase = 8;
      }
      case 8 -> {
        if (!ready(recovery)) return false;
        row.addProperty("firstRecoveryDrawn", true);
        hold = ProductionPreparationAudit.arm();
        drawBaseline = GraphicDrawAudit.state().rendered();
        entered = prepare();
        phase = 9;
      }
      case 9 -> {
        if (!hold.entered) return false;
        held();
        require(cancelActive(), "Entered preparation cannot be cancelled");
        press("Cancel preparation");
        phase = 10;
      }
      case 10 -> {
        var operation = entered.attempt().operation().orElseThrow().snapshot();
        if (!operation.cancellationRequested()) return false;
        held();
        require(!operation.terminal(), "Entered cancel claimed completion before drain");
        require(!cancelActive(), "Draining preparation still allows Cancel");
        row.addProperty("enteredCancellationRequested", true);
        row.addProperty("enteredInputChargedUntilDrain", heldBytes);
        row.addProperty("workerThread", hold.thread);
        capture = new FrameCapture(root);
        phase = 11;
      }
      case 11 -> {
        held();
        String name = "semantic-cancel-" + basis + "-entered";
        if (!capture.poll(mc, name)) return false;
        row.add("enteredCapture", capture.receipt(name));
        hold.release();
        phase = 12;
      }
      case 12 -> {
        if (!settled(entered)) return false;
        if (!cancelledFeedback()) return false;
        var outcome = entered.attempt().completion().toCompletableFuture().join();
        require(
            outcome.state() == ClientGraphicHost.State.CANCELLED,
            "Entered cancel returned " + outcome.state());
        require(GraphicDrawAudit.state().rendered() == drawBaseline, "Entered cancel drew late");
        row.addProperty("enteredOutcome", outcome.state().name());
        row.addProperty("enteredDrainZero", true);
        recovery = prepare();
        phase = 13;
      }
      case 13 -> {
        if (!ready(recovery)) return false;
        require(
            SemanticProfileAudit.count() == providerBaseline + 4,
            "Unexpected provider entry count");
        row.addProperty("finalRecoveryDrawn", true);
        row.addProperty("readyCancelDisabled", !cancelActive());
        if (basis == 0) {
          basis = 1;
          drawBaseline = GraphicDrawAudit.state().rendered();
          press("Preview current draft");
          phase = 14;
        } else {
          ProductionPreparationAudit.stop();
          phase = 15;
        }
      }
      case 14 -> {
        if (!row.has("draftBeforeReveal")) row.add("draftBeforeReveal", currentView());
        if (!reveal.getAsBoolean()) return false;
        if (!SemanticProfileAudit.last("DRAFT", draft)
            || GraphicDrawAudit.state().rendered() <= drawBaseline) return false;
        if (!root.getNarrationMessage().getString().contains("Preview ready.")) return false;
        phase = 0;
      }
      case 15 -> {
        return true;
      }
      default -> throw new IllegalStateException("Unknown cancel phase");
    }
    return false;
  }

  private void toggle() {
    var box =
        UiProbe.children(root).stream()
            .filter(Checkbox.class::isInstance)
            .map(Checkbox.class::cast)
            .filter(w -> w.getMessage().getString().equals("Looted"))
            .findFirst()
            .orElseThrow();
    require(box.active && UiProbe.focusControl(root, box), "Subject toggle is not mounted");
    require(NativeBindings.activateFocused(root), "Subject toggle refused Space");
  }

  private ProductionPreparationAudit.Entry prepare() {
    int before = ProductionPreparationAudit.requests();
    var diagnostic = new JsonObject();
    diagnostic.addProperty("phase", phase);
    diagnostic.addProperty("requestsBefore", before);
    diagnostic.addProperty("readingBefore", root.getNarrationMessage().getString());
    diagnostic.addProperty(
        "buttonIdentity", System.identityHashCode(UiProbe.button(root, "Prepare preview")));
    diagnostic.addProperty(
        "viewStateBefore", entered == null ? "none" : entered.view().snapshot().state().name());
    row.add("lastPrepare", diagnostic);
    press("Prepare preview");
    diagnostic.addProperty("requestsAfter", ProductionPreparationAudit.requests());
    diagnostic.addProperty("readingAfter", root.getNarrationMessage().getString());
    diagnostic.addProperty(
        "viewStateAfter", entered == null ? "none" : entered.view().snapshot().state().name());
    require(
        ProductionPreparationAudit.requests() == before + 1, "Prepare did not make one request");
    return ProductionPreparationAudit.latest();
  }

  private boolean ready(ProductionPreparationAudit.Entry entry) {
    if (!entry.attempt().completion().toCompletableFuture().isDone()) return false;
    var result = entry.attempt().completion().toCompletableFuture().join();
    require(
        result.state() == ClientGraphicHost.State.READY,
        "Recovery did not become READY: " + result);
    if (!reveal.getAsBoolean() || GraphicDrawAudit.state().rendered() <= drawBaseline) return false;
    require(GraphicDrawAudit.lastRendered().camera().equals(camera), "Recovery reset camera");
    if (!root.getNarrationMessage().getString().contains("Preview ready.")) return false;
    require(!cancelActive(), "Ready recovery still allows Cancel");
    return true;
  }

  private boolean settled(ProductionPreparationAudit.Entry entry) {
    return hold.exited
        && entry.attempt().completion().toCompletableFuture().isDone()
        && host.retainedInput().bytes() == 0
        && host.retainedOutput().bytes() == 0
        && host.nativeOwnership().bytes() == 0;
  }

  private void held() {
    heldBytes = host.retainedInput().bytes();
    require(
        hold.entered
            && !hold.exited
            && heldBytes > 0
            && !entered.attempt().completion().toCompletableFuture().isDone(),
        "Entered worker or charged input ended before explicit drain");
  }

  private boolean cancelActive() {
    return UiProbe.button(root, "Cancel preparation").active;
  }

  private boolean cancelledFeedback() {
    // Service completion can precede the mounted status/command packet. Await the actual
    // presented acknowledgement, not a tick delay or a stale button's cached active flag.
    boolean current =
        root.getNarrationMessage().getString().contains("Preview preparation cancelled.");
    if (current) row.addProperty("cancelledFeedbackBeforeRecovery", true);
    return current;
  }

  private void press(String label) {
    var button = UiProbe.button(root, label);
    require(button.active && button.visible, "Inactive semantic control: " + label);
    NativeBindings.press(button);
  }

  private ClientSettings candidate() {
    return editor.view().snapshot().orElseThrow().inspect().candidate().orElseThrow().value();
  }

  JsonObject report() {
    var result = new JsonObject();
    result.addProperty("phase", phase);
    result.addProperty("complete", phase == 15);
    result.addProperty(
        "sameEditor",
        !workflow.isOpen() || workflow.editor(StyleSettingsStore.DEFINITION) == editor);
    if (workflow.isOpen()) result.add("currentView", currentView());
    result.add("cases", rows);
    return result;
  }

  private JsonObject currentView() {
    var value = new JsonObject();
    value.addProperty("reading", root.getNarrationMessage().getString());
    value.addProperty("draws", GraphicDrawAudit.state().rendered());
    value.addProperty("waitingDraws", GraphicDrawAudit.state().waiting());
    value.addProperty("drawBaseline", drawBaseline);
    if (ProductionPreparationAudit.requests() > 0)
      value.addProperty(
          "hostState", ProductionPreparationAudit.latest().view().snapshot().state().name());
    var widget =
        UiProbe.children(root).stream()
            .filter(net.minecraft.client.gui.components.AbstractWidget.class::isInstance)
            .map(net.minecraft.client.gui.components.AbstractWidget.class::cast)
            .filter(w -> w.getMessage().getString().equals("Profile preview"))
            .findFirst();
    if (widget.isPresent()) {
      var w = widget.orElseThrow();
      value.addProperty(
          "viewport", w.getX() + "," + w.getY() + "," + w.getWidth() + "," + w.getHeight());
      var panel =
          UiProbe.children(root).stream()
              .filter(ScrollFrame.class::isInstance)
              .map(ScrollFrame.class::cast)
              .filter(p -> p.children().contains(w))
              .findFirst();
      value.addProperty(
          "centerVisible",
          panel.isPresent()
              && panel
                  .orElseThrow()
                  .isMouseOver(w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0));
    }
    return value;
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
