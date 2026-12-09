package design.inherent.lootr_styled.verification;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.ClientRuntime;
import design.inherent.lootr_styled.client.NativeUi;
import design.inherent.lootr_styled.client.StylePreviewCapture;
import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.lootr_styled.profile.LocalFiles;
import design.inherent.lootr_styled.resources.BarrelPreviewInputs;
import design.inherent.lootr_styled.resources.ChestPreviewInputs;
import design.inherent.lootr_styled.resources.EmfSupport;
import design.inherent.reform.minecraft.client.ClientMeshGraphic;
import design.inherent.reform.minecraft.client.PreviewPresentation;
import design.inherent.reform.presentation.graphics.GraphicCamera;
import design.inherent.reform.presentation.graphics.GraphicLedger;
import design.inherent.reform.presentation.graphics.GraphicLimits;
import java.nio.file.Files;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Test-only domain draw witness, not the production provider, scheduler, or configuration UI. */
final class IsolatedGraphicProbe {
  private final ClientSettings settings;
  private final java.util.UUID generation;
  private final byte[] originalSettings;
  private final BooleanSupplier current;
  private final Screen parent;
  private final Object pack;
  private final GraphicLimits limits =
      new GraphicLimits(
          16 * 1024 * 1024, 16 * 1024 * 1024, 16 * 1024 * 1024, 256, 128 * 1024 * 1024);
  private final GraphicLedger ledger = new GraphicLedger(limits);
  private final JsonArray subjects = new JsonArray();
  private ClientMeshGraphic graphic;
  private JsonObject subject;
  private int index, ticks;
  private boolean closing, used;
  private final boolean motion;
  private final boolean stateGrid;
  private String closedMotionGeometry;
  private volatile boolean screenshot;

  IsolatedGraphicProbe() throws Exception {
    stateGrid =
        Files.exists(
            net.minecraft.client.Minecraft.getInstance()
                .gameDirectory
                .toPath()
                .resolve(".lootr-styled-state-grid"));
    motion =
        Files.exists(
            net.minecraft.client.Minecraft.getInstance()
                .gameDirectory
                .toPath()
                .resolve(".lootr-styled-motion-geometry"));
    if (stateGrid && motion)
      throw new IllegalArgumentException("The static state grid cannot run the motion fixture");
    this.pack = PreviewProbeAccess.activePack();
    this.generation = PreviewProbeAccess.generation(pack);
    this.originalSettings =
        Files.readAllBytes(ClientRuntime.configuration().root().resolve("settings.json"));
    this.settings = ClientSettings.parse(originalSettings);
    this.current = () -> StylePreviewCapture.resourceCurrent(generation);
    this.parent = NativeUi.current();
  }

  JsonObject tick(Minecraft mc) throws Exception {
    if (!current.getAsBoolean())
      throw new IllegalStateException("The fixture's captured source changed");
    if (graphic == null) {
      if (index == (stateGrid ? 12 : 4)) {
        if (!java.util.Arrays.equals(
            originalSettings,
            Files.readAllBytes(ClientRuntime.configuration().root().resolve("settings.json"))))
          throw new IllegalStateException("The low-level domain witness changed settings");
        var result = new JsonObject();
        result.addProperty("settingsUnchanged", true);
        result.add("subjects", subjects);
        result.addProperty("peakKnownNativeBytes", ledger.state().peakBytes());
        result.addProperty("peakNativeObjects", ledger.state().peakResources());
        result.addProperty("remainingKnownNativeBytes", ledger.state().bytes());
        result.addProperty("remainingNativeObjects", ledger.state().resources());
        result.addProperty(
            "materialPolicy",
            "Fixture-declared cutout0.1/back/nearest/clamp; no automatic world-material policy claim");
        result.addProperty(
            "scope",
            "Actual packaged domain geometry/still textures in shared viewport; static rig reference only. No production host, native-input freshness, worker scheduling, animation, or world simulation qualification");
        result.addProperty("motionGeometry", motion);
        result.addProperty("stateGrid", stateGrid);
        if (stateGrid)
          result.addProperty(
              "scope",
              "Twelve isolated static artwork subjects: ordinary/trapped/barrel, looted/unlooted, closed/open. Independent axes, fixture labels/narration, and actual submitted resources. Not production controls, world lighting, shaders, color-discrimination or spoken-narration acceptance.");
        if (motion)
          result.addProperty(
              "scope",
              "Actual detached expression-driven pose geometry submitted to the shared mesh viewport; not continuous playback, production controls, synchronized A/B animation, or world simulation");
        return result;
      }
      prepare(mc);
      ticks = 0;
      closing = used = screenshot = false;
      return null;
    }
    if (graphic.failure().isPresent())
      throw new IllegalStateException(
          "The shared native viewport refused the domain scene", graphic.failure().orElseThrow());
    used |= graphic.state().outstandingUses() > 0;
    if (!closing) {
      if (++ticks < 24) return null;
      if (ticks == 24) {
        NativeWorld.screenshot(mc, "isolated-preview-" + index, () -> screenshot = true);
        return null;
      }
      if (!screenshot) return null;
      if (!used)
        throw new IllegalStateException("The domain viewport never acquired a native render use");
      graphic.close();
      NativeUi.open(parent);
      closing = true;
      ticks = 0;
      return null;
    }
    if (!graphic.state().released()) {
      if (++ticks > 120)
        throw new IllegalStateException(
            "The domain viewport did not retire its native uses: " + graphic.state());
      return null;
    }
    if (ledger.state().bytes() != 0 || ledger.state().resources() != 0)
      throw new IllegalStateException(
          "The domain viewport retained native allocations after confirmed release");
    subject.addProperty("nativeUseObserved", used);
    subject.addProperty("actualReleaseConfirmed", true);
    subjects.add(subject);
    graphic = null;
    index++;
    return null;
  }

  private void prepare(Minecraft mc) throws Exception {
    if (!PreviewProbeAccess.generation(pack).equals(generation))
      throw new IllegalStateException("The domain capture and resource generation differ");
    boolean chest = index < (stateGrid ? 8 : 2), open = index % 2 == 1;
    boolean trapped = stateGrid && index >= 4 && index < 8;
    boolean looted = stateGrid ? index % 4 >= 2 : motion && chest ? false : open;
    boolean emf =
        !Files.readString(mc.gameDirectory.toPath().resolve("lootr-styled-probe-mode.txt"))
            .strip()
            .equals("native");
    var support = emf ? EmfSupport.inspect(Optional.of("3.3.12")) : EmfSupport.ABSENT;
    long start = System.nanoTime();
    PreviewProbeAccess.GraphicInput prepared;
    try (var local = LocalFiles.open(ClientRuntime.configuration().root())) {
      if (chest) {
        var source =
            ChestPreviewInputs.capture(
                ClientRuntime.targets(),
                new ChestPreviewInputs.Subject(settings, trapped, looted, open ? 1 : 0),
                PreviewProbeAccess.lower(pack),
                local,
                PreviewProbeAccess::validateModel,
                support,
                PreviewProbeAccess.ordinaryChestIsolated(),
                () -> {});
        prepared =
            motion
                ? PreviewProbeAccess.animatedChestScene(source, limits, ledger, open)
                : PreviewProbeAccess.chestScene(source, limits, ledger);
        if (motion) {
          String geometry =
              design.inherent.lootr_styled.resources.TextureImages.hash(
                  prepared
                      .scene()
                      .mesh()
                      .vertices()
                      .toString()
                      .getBytes(java.nio.charset.StandardCharsets.UTF_8));
          if (!open) closedMotionGeometry = geometry;
          else if (geometry.equals(closedMotionGeometry))
            throw new IllegalStateException(
                "The requested motion did not change actual submitted geometry");
          if (emf
              && Files.readString(mc.gameDirectory.toPath().resolve("lootr-styled-probe-mode.txt"))
                  .strip()
                  .equals("fresh")
              && source.rig().isEmpty())
            throw new IllegalStateException("Fresh motion fixture fell back to native geometry");
        }
      } else {
        var source =
            BarrelPreviewInputs.capture(
                ClientRuntime.targets(),
                new BarrelPreviewInputs.Subject(settings, looted, open),
                PreviewProbeAccess.lower(pack),
                local,
                PreviewProbeAccess::validateModel,
                support,
                PreviewProbeAccess.ordinaryChestIsolated(),
                () -> {});
        prepared = PreviewProbeAccess.barrelScene(source, limits, ledger);
      }
    }
    subject = new JsonObject();
    subject.addProperty("container", trapped ? "trapped_chest" : chest ? "chest" : "barrel");
    subject.addProperty("looted", looted);
    subject.addProperty("evaluatedMotion", motion && chest);
    subject.addProperty("requestedOpen", open);
    subject.addProperty("nativeLidHasGeometry", prepared.nativeLidHasGeometry());
    subject.addProperty("nativeLockHasGeometry", prepared.nativeLockHasGeometry());
    subject.addProperty("triangles", prepared.scene().mesh().triangles().size());
    subject.addProperty("textures", prepared.scene().textures().size());
    if (stateGrid) {
      subject.addProperty("capture", "isolated-preview-" + index + ".png");
      subject.addProperty("geometrySha256", geometryHash(prepared.scene()));
      subject.addProperty("textureSha256", textureHash(prepared.scene()));
    }
    subject.addProperty("cpuPreparationNanos", System.nanoTime() - start);
    graphic = ClientMeshGraphic.prepare(prepared.scene(), ledger, 8, current);
    String caption =
        (trapped ? "Trapped chest" : chest ? "Chest" : "Barrel")
            + " / "
            + (looted ? "Looted" : "Unlooted")
            + " appearance / "
            + (open ? "Open" : "Closed")
            + (chest ? " lid" : " barrel");
    var view =
        graphic.widget(
            Component.literal(
                stateGrid
                    ? caption
                    : "Isolated " + (chest ? "chest" : "barrel") + " reference pose"),
            () -> GraphicCamera.STANDARD,
            PreviewPresentation.standard());
    if (stateGrid) {
      subject.addProperty("caption", caption);
      subject.addProperty("narration", NativeBindings.narration(view));
    }
    NativeUi.open(
        new Screen(Component.literal("Packaged domain preview witness")) {
          @Override
          protected void init() {
            if (stateGrid) {
              var label =
                  new net.minecraft.client.gui.components.StringWidget(
                      Component.literal(caption), mc.font);
              label.setPosition(12, 12);
              label.setWidth(Math.max(1, width - 24));
              addRenderableWidget(label);
            }
            view.setPosition(12, stateGrid ? 32 : 12);
            view.setWidth(Math.max(1, width - 24));
            view.setHeight(Math.max(1, height - (stateGrid ? 44 : 24)));
            addRenderableWidget(view);
          }
        });
  }

  static String geometryHash(design.inherent.reform.presentation.graphics.GraphicScene scene) {
    return design.inherent.lootr_styled.resources.TextureImages.hash(
        (scene.mesh().vertices().toString() + scene.mesh().triangles())
            .getBytes(java.nio.charset.StandardCharsets.UTF_8));
  }

  static String textureHash(design.inherent.reform.presentation.graphics.GraphicScene scene)
      throws Exception {
    var hash = java.security.MessageDigest.getInstance("SHA-256");
    for (var entry :
        scene.textures().entrySet().stream()
            .sorted(java.util.Comparator.comparing(value -> value.getKey().toString()))
            .toList()) {
      hash.update(entry.getKey().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
      hash.update((byte) 0);
      hash.update(
          (entry.getValue().width() + "x" + entry.getValue().height() + "\n")
              .getBytes(java.nio.charset.StandardCharsets.UTF_8));
      for (int pixel : entry.getValue().argb()) {
        hash.update((byte) (pixel >>> 24));
        hash.update((byte) (pixel >>> 16));
        hash.update((byte) (pixel >>> 8));
        hash.update((byte) pixel);
      }
    }
    return java.util.HexFormat.of().formatHex(hash.digest());
  }
}
