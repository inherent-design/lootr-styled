package design.inherent.lootr_styled.client;

import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.lootr_styled.resources.ChestPreviewInputs;
import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.minecraft.client.*;
import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.graphics.*;
import design.inherent.reform.reference.ReferenceStamp;
import design.inherent.reform.value.ValueType;
import java.io.DataOutputStream;
import java.io.OutputStream;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicReference;

/** Same original captures and providers; only admitted chests supply a changing contribution. */
final class StyleAnimatedProviders {
  private StyleAnimatedProviders() {}

  static final class Draft
      implements ClientCapturedGraphicProvider<ClientSettings, StyleGraphicSubject> {
    private final StyleGraphicProvider original;
    private final StylePreviewPlayback playback;

    Draft(GraphicLimits limits, StylePreviewPlayback playback) {
      original = new StyleGraphicProvider(limits);
      this.playback = playback;
    }

    public DocumentId id() {
      return original.id();
    }

    public ValueType<StyleGraphicSubject> subjectType() {
      return original.subjectType();
    }

    public GraphicLimits limits() {
      return original.limits();
    }

    public ReferenceStamp resourceStamp() {
      return original.resourceStamp();
    }

    public CompletionStage<GraphicScenePreparation> prepareCaptured(
        CapturedGraphicRequest<ClientSettings, StyleGraphicSubject> request,
        ClientGraphicWork work) {
      if (request.subject().container() == StyleGraphicSubject.Container.BARREL)
        return original.prepareCaptured(request, work);
      return StyleAnimatedProviders.prepare(
          playback, "selected", request.stamp(), work, original.captureChest(request, work));
    }
  }

  static final class Applied implements ClientLoadedGraphicProvider<StyleGraphicSubject> {
    private final StyleAppliedGraphicProvider original;
    private final StylePreviewPlayback playback;

    Applied(GraphicLimits limits, StylePreviewPlayback playback) {
      original = new StyleAppliedGraphicProvider(limits);
      this.playback = playback;
    }

    public DocumentId id() {
      return original.id();
    }

    public ValueType<StyleGraphicSubject> subjectType() {
      return original.subjectType();
    }

    public GraphicLimits limits() {
      return original.limits();
    }

    public ReferenceStamp resourceStamp() {
      return original.resourceStamp();
    }

    public CompletionStage<GraphicScenePreparation> prepare(
        LoadedGraphicRequest<StyleGraphicSubject> request, ClientGraphicWork work) {
      if (request.subject().container() == StyleGraphicSubject.Container.BARREL)
        return original.prepare(request, work);
      var input =
          work.onClient(
              () ->
                  NativeUi.activePack()
                      .filter(pack -> pack.id().equals(request.stamp().resources().snapshot()))
                      .flatMap(GeneratedPack::preparation)
                      .flatMap(ClientRuntime.Preparation::appliedPreview)
                      .orElseThrow(
                          () ->
                              new PolicyRefusal(
                                  "lootr_styled.preview.current_unavailable",
                                  "Current appearance preview is unavailable. Inspect resource details; the applied appearance is unchanged."))
                      .chest(
                          request.subject().container()
                              == StyleGraphicSubject.Container.TRAPPED_CHEST,
                          request.subject().looted(),
                          request.subject().lid()));
      return StyleAnimatedProviders.prepare(playback, "current", request.stamp(), work, input);
    }
  }

  private record Input(ChestPreviewInputs input, long activation) {}

  private record Prepared(StyleChangingChest.Prepared motion, long activation) {}

  private static CompletionStage<GraphicScenePreparation> prepare(
      StylePreviewPlayback playback,
      String branch,
      GraphicSourceStamp stamp,
      ClientGraphicWork work,
      CompletionStage<ChestPreviewInputs> captured) {
    var owned = new AtomicReference<StyleChangingChest>();
    return captured
        .thenCompose(input -> work.onClient(() -> new Input(input, playback.activation())))
        .thenCompose(
            input ->
                work.onWorker(
                    () -> {
                      var motion =
                          StyleChangingChest.prepare(
                              input.input(), stamp, work.ledger(), work::checkpoint);
                      owned.set(motion.owner());
                      var data = motion.data();
                      var facts = new ArrayList<>(data.facts());
                      facts.add(
                          new GraphicSceneData.Fact(
                              StyleSceneComparison.IDENTITY,
                              "Complete captured motion inputs",
                              identity(input.input(), work)));
                      input
                          .input()
                          .selections()
                          .ifPresent(
                              selection -> StyleGraphicProvider.selectionFacts(facts, selection));
                      StyleGraphicProvider.resourceFacts(facts, input.input().diagnostics());
                      var result =
                          new GraphicMotionData(
                              data.stamp(),
                              data.initialMesh(),
                              data.materials(),
                              data.textures(),
                              data.capacity(),
                              data.camera(),
                              facts);
                      result.requireBudget(work.ledger().limits());
                      return new Prepared(
                          new StyleChangingChest.Prepared(motion.owner(), result),
                          input.activation());
                    }))
        .thenCompose(
            prepared ->
                work.onClient(
                    () -> {
                      playback.install(branch, prepared.motion().owner(), prepared.activation());
                      return (GraphicScenePreparation)
                          new GraphicScenePreparation.ChangingReady(prepared.motion().data());
                    }))
        .whenComplete(
            (result, failure) -> {
              if (failure != null && owned.get() != null) owned.get().close();
            });
  }

  /** Full captured dependency bytes, not a first-pose image or profile-name comparison. */
  private static String identity(ChestPreviewInputs input, ClientGraphicWork work)
      throws Exception {
    var digest = MessageDigest.getInstance("SHA-256");
    var scratch = work.ledger().reserve(8192, 1);
    try (var out =
        new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), digest))) {
      out.writeUTF("lootr-styled/chest-reference/4s/20hz/native-easing/isolated-expressions/v2");
      out.writeUTF(input.chest().toString());
      out.writeUTF(input.texture().toString());
      out.writeUTF(input.rig().map(Object::toString).orElse("native"));
      // Pose belongs to the common clock. The frozen preparation admits the entire motion
      // family, including a retained projected gesture, rather than only its first lid value.
      var bytes = new byte[8192];
      for (var id :
          input.resources().ids().stream()
              .sorted(java.util.Comparator.comparing(Object::toString))
              .toList()) {
        work.checkpoint();
        var name = id.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        out.writeInt(name.length);
        out.write(name);
        try (var source = input.resources().open(id).orElseThrow()) {
          long length = 0;
          var content = MessageDigest.getInstance("SHA-256");
          for (int read; (read = source.read(bytes)) != -1; ) {
            work.checkpoint();
            content.update(bytes, 0, read);
            length = Math.addExact(length, read);
          }
          out.writeLong(length);
          out.write(content.digest());
        }
      }
    } finally {
      scratch.close();
    }
    return java.util.HexFormat.of().formatHex(digest.digest());
  }
}
