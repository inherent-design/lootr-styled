package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.ClientRuntime;
import design.inherent.lootr_styled.client.NativeUi;
import design.inherent.lootr_styled.client.StylePreferences;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.minecraft.client.ClientDestination;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientFileSettings;
import design.inherent.reform.minecraft.client.NavigationAttempt;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;

/** Invalid startup Home; an explicit fixture marker additionally checks original-owner recovery. */
final class UnavailableHomeProbe {
  private final Screen parent;
  private final ClientEditingWorkflow workflow;
  private final Path file;
  private final byte[] bytes;
  private final BasicFileAttributes attributes;
  private final long reads = UiCostAudit.settingsReads();
  private final long discoveries = UiCostAudit.discoveries();
  private final long preparations = UiCostAudit.preparations();
  private final JsonObject result = new JsonObject();
  private int stage;
  private boolean captured;
  private final boolean recoveryCheck;
  private java.util.concurrent.CompletableFuture<NavigationAttempt.Result> recoveryAttempt;
  private long retryReads;
  private int recoveryTicks;
  private FrameCapture recoveryCapture;

  UnavailableHomeProbe(Minecraft mc) throws Exception {
    recoveryCheck =
        Files.isRegularFile(mc.gameDirectory.toPath().resolve(".lootr-styled-recovery-check"));
    file = ClientRuntime.configuration().root().resolve("settings.json");
    bytes = Files.readAllBytes(file);
    attributes = Files.readAttributes(file, BasicFileAttributes.class);
    var expected =
        Files.readString(mc.gameDirectory.toPath().resolve(".lootr-styled-unavailable-home"))
            .strip();
    if (!expected.equals(
            java.util.HexFormat.of()
                .formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)))
        || !Arrays.equals(bytes, "{\"format\":".getBytes(java.nio.charset.StandardCharsets.UTF_8)))
      throw new IllegalStateException("Unavailable fixture must retain its exact invalid file");
    requireUnavailable();
    if (reads < 1) throw new IllegalStateException("Settings read observer did not see startup");
    result.addProperty("startupSettingsReads", reads);
    result.addProperty("startupCatalogueDiscoveries", discoveries);
    result.addProperty("initialLifecycle", StylePreferences.settings().status().lifecycle().name());
    var codes = new JsonArray();
    StylePreferences.settings()
        .status()
        .report()
        .issues()
        .forEach(issue -> codes.add(issue.code()));
    result.add("initialIssueCodes", codes);
    parent = NativeUi.current();
    workflow = StylePreferences.open(parent);
    NativeUi.open(workflow.screen());
    UiCostAudit.watch(workflow.screen(), "unopened-home");
  }

  JsonObject tick(Minecraft mc) throws Exception {
    if (stage >= 10) return recovery(mc);
    if (stage == 0) {
      if (UiCostAudit.samples() < 8 || !NativeBindings.unobscured(mc)) return null;
      if (NativeUi.current() != workflow.screen()
          || !(workflow.navigation().current().orElseThrow() instanceof ClientDestination.Home))
        throw new IllegalStateException("Unavailable source prevented the real Home destination");
      unchanged();
      var documents = workflow.documents();
      if (documents.size() != 1
          || documents.getFirst().opened()
          || documents.getFirst().available()
          || documents.getFirst().busy()
          || !documents.getFirst().summary().getString().equals("Settings unavailable"))
        throw new IllegalStateException("Home invented source readiness or admitted its owner");
      var buttons = new JsonArray();
      UiProbe.children(workflow.screen()).stream()
          .filter(Button.class::isInstance)
          .map(Button.class::cast)
          .forEach(button -> buttons.add(button.getMessage().getString()));
      if (!buttons.contains(new com.google.gson.JsonPrimitive("Settings"))
          || !buttons.contains(new com.google.gson.JsonPrimitive("Profiles")))
        throw new IllegalStateException("Home lost the actual Settings or Profiles destination");
      result.add("nativeButtons", buttons);
      result.addProperty("cachedUnavailableReason", documents.getFirst().summary().getString());
      result.addProperty("openedDocuments", 0);
      result.addProperty("availableDocuments", 0);
      var paint = UiCostAudit.finish();
      if (paint.get("otherResourceContentLookupsInCallback").getAsLong() != 0
          || paint.get("nativeMenuBackgroundLookupsInCallback").getAsLong() > 1
          || paint.get("providerEntriesInCallback").getAsLong() != 0)
        throw new IllegalStateException("Unavailable Home performed resource work: " + paint);
      result.add("paint", paint);
      NativeWorld.screenshot(mc, "unavailable-home", () -> captured = true);
      stage = 1;
    } else if (stage == 1) {
      if (!captured) return null;
      unchanged();
      if (recoveryCheck) {
        result.addProperty("settingsReadsDuringHome", UiCostAudit.settingsReads() - reads);
        result.addProperty(
            "catalogueDiscoveriesDuringHome", UiCostAudit.discoveries() - discoveries);
        result.addProperty("providerEntriesDuringHome", UiCostAudit.preparations() - preparations);
        recoveryAttempt =
            workflow
                .navigation()
                .open(new ClientDestination.Document(StyleSettingsStore.DEFINITION.id()))
                .completion()
                .toCompletableFuture();
        stage = 10;
        return null;
      }
      NativeBindings.press(UiProbe.button(workflow.screen(), "Done"));
      stage = 2;
    } else {
      if (workflow.isOpen() || NativeUi.current() != parent) return null;
      unchanged();
      result.addProperty("closedCleanly", true);
      result.addProperty("sameInvalidFileAndIdentity", true);
      result.addProperty("settingsReadsDuringHome", UiCostAudit.settingsReads() - reads);
      result.addProperty("catalogueDiscoveriesDuringHome", UiCostAudit.discoveries() - discoveries);
      result.addProperty("providerEntriesDuringHome", UiCostAudit.preparations() - preparations);
      result.addProperty("finalLifecycle", StylePreferences.settings().status().lifecycle().name());
      return result;
    }
    return null;
  }

  /** Optional affected recovery check, using only this marked fixture's original binding. */
  private JsonObject recovery(Minecraft mc) throws Exception {
    result.addProperty("recoveryStage", stage);
    result.addProperty("observedReads", UiCostAudit.settingsReads());
    result.addProperty(
        "observedLifecycle", StylePreferences.settings().status().lifecycle().name());
    if (++recoveryTicks > 300) throw new IllegalStateException("Original recovery did not settle");
    if (stage == 10) {
      if (!recoveryAttempt.isDone()) return null;
      if (recoveryAttempt.join().outcome() != NavigationAttempt.Outcome.UNAVAILABLE
          || workflow.documents().getFirst().opened()
          || NativeUi.current() != workflow.screen()
          || !Arrays.equals(bytes, Files.readAllBytes(file)))
        throw new IllegalStateException(
            "Recovery invented readiness or changed the malformed source");
      if (recoveryCapture == null) recoveryCapture = new FrameCapture(workflow.screen());
      if (!recoveryCapture.poll(mc, "unavailable-recovery-body")) return null;
      var retry = UiProbe.button(workflow.screen(), "Retry");
      if (!retry.active) return null;
      result.addProperty("unavailableOutcomeRetained", true);
      result.addProperty("originalRetryMounted", true);
      retryReads = UiCostAudit.settingsReads();
      pressRecovery(retry);
      stage = 11;
    } else if (stage == 11) {
      if (UiCostAudit.settingsReads() <= retryReads
          || StylePreferences.settings().status().lifecycle()
              == ClientFileSettings.Lifecycle.INITIALIZING) return null;
      requireUnavailable();
      if (workflow.documents().getFirst().opened()
          || !Arrays.equals(bytes, Files.readAllBytes(file)))
        throw new IllegalStateException("Malformed Retry opened an editor or repaired the source");
      var retry = UiProbe.button(workflow.screen(), "Retry");
      if (!retry.active) return null;
      result.addProperty("malformedRetryRemainsUnavailable", true);
      Files.writeString(file, ClientSettings.STARTER);
      result.addProperty("externalFixtureRepair", true);
      pressRecovery(retry);
      stage = 12;
    } else if (stage == 12) {
      if (StylePreferences.settings().status().lifecycle() != ClientFileSettings.Lifecycle.READY
          || !workflow.documents().getFirst().opened()) return null;
      var editor = workflow.editor(StyleSettingsStore.DEFINITION);
      if (workflow.documents().size() != 1
          || editor.view().dirty()
          || !ClientSettings.DEFAULTS.equals(ClientSettings.parse(Files.readAllBytes(file)))
          || workflow.screen().getNarrationMessage().getString().contains("Settings unavailable"))
        throw new IllegalStateException(
            "Recovery lost the original document or retained stale error");
      result.addProperty("oneOriginalEditor", true);
      result.addProperty("sameWorkflow", NativeUi.current() == workflow.screen());
      result.addProperty("staleUnavailableNoticeRemoved", true);
      captured = false;
      recoveryCapture = new FrameCapture(workflow.screen());
      stage = 13;
    } else if (stage == 13) {
      if (!recoveryCapture.poll(mc, "unavailable-recovered")) return null;
      pressRecovery(UiProbe.button(workflow.screen(), "Done"));
      stage = 14;
    } else {
      result.addProperty("workflowStillOpen", workflow.isOpen());
      result.addProperty("returnedToParent", NativeUi.current() == parent);
      if (workflow.isOpen() || NativeUi.current() != parent) return null;
      if (!ClientSettings.STARTER.equals(Files.readString(file)))
        throw new IllegalStateException("Recovery or close rewrote repaired settings");
      result.addProperty("closedCleanly", true);
      result.addProperty("finalLifecycle", StylePreferences.settings().status().lifecycle().name());
      result.addProperty("recoveryComplete", true);
      return result;
    }
    return null;
  }

  private void pressRecovery(Button retry) {
    double x = retry.getX() + retry.getWidth() / 2.0;
    double y = retry.getY() + retry.getHeight() / 2.0;
    result.addProperty("retryX", x);
    result.addProperty("retryY", y);
    var screen = workflow.screen();
    boolean handled = NativeBindings.pointerDown(screen, x, y);
    NativeBindings.pointerUp(screen, x, y);
    if (!handled) throw new IllegalStateException("The actual root did not admit its Retry click");
  }

  JsonObject observations() {
    return result;
  }

  private static void requireUnavailable() {
    var status = StylePreferences.settings().status();
    if (status.lifecycle() != ClientFileSettings.Lifecycle.UNAVAILABLE
        || status.effective().isPresent()
        || status.report().valid())
      throw new IllegalStateException("The actual startup file did not remain unavailable");
  }

  private void unchanged() throws Exception {
    requireUnavailable();
    var now = Files.readAttributes(file, BasicFileAttributes.class);
    if (!Arrays.equals(bytes, Files.readAllBytes(file))
        || !attributes.lastModifiedTime().equals(now.lastModifiedTime())
        || !java.util.Objects.equals(attributes.fileKey(), now.fileKey())
        || UiCostAudit.settingsReads() != reads
        || UiCostAudit.discoveries() != discoveries
        || UiCostAudit.preparations() != preparations)
      throw new IllegalStateException(
          "Unavailable Home reread, discovered, prepared, or changed its file");
  }
}
