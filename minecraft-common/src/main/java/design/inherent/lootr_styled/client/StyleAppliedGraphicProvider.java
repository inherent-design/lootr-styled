package design.inherent.lootr_styled.client;

import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.minecraft.client.ClientGraphicWork;
import design.inherent.reform.minecraft.client.ClientLoadedGraphicProvider;
import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.graphics.*;
import design.inherent.reform.reference.ReferenceStamp;
import design.inherent.reform.value.ValueType;
import java.util.List;
import java.util.concurrent.CompletionStage;

/** The applied generation has no dependency on the edited document's validity or saved revision. */
final class StyleAppliedGraphicProvider
    implements ClientLoadedGraphicProvider<StyleGraphicSubject> {
  private final GraphicLimits limits;
  private final StyleGraphicProvider identity;

  StyleAppliedGraphicProvider(GraphicLimits limits) {
    this.limits = limits;
    identity = new StyleGraphicProvider(limits);
  }

  public DocumentId id() {
    return DocumentId.parse("lootr_styled:applied_preview");
  }

  public ValueType<StyleGraphicSubject> subjectType() {
    return StyleGraphicSubject.TYPE;
  }

  public GraphicLimits limits() {
    return limits;
  }

  public ReferenceStamp resourceStamp() {
    return identity.resourceStamp();
  }

  public CompletionStage<GraphicScenePreparation> prepare(
      LoadedGraphicRequest<StyleGraphicSubject> request, ClientGraphicWork work) {
    return work.onClient(
            () ->
                NativeUi.activePack()
                    .filter(pack -> pack.id().equals(request.stamp().resources().snapshot()))
                    .flatMap(GeneratedPack::preparation)
                    .flatMap(ClientRuntime.Preparation::appliedPreview)
                    .orElseThrow(
                        () ->
                            new PolicyRefusal(
                                "lootr_styled.preview.current_unavailable",
                                "Current appearance preview is unavailable. Inspect resource details; the applied appearance is unchanged.")))
        .thenCompose(
            applied ->
                work.onWorker(
                    () -> {
                      var scene =
                          StyleComparisonProvider.prepareCurrent(
                              applied, request.subject(), work, limits);
                      var facts =
                          List.of(
                              StyleSceneComparison.identity(scene, work::checkpoint),
                              new GraphicSceneData.Fact(
                                  DocumentId.parse("lootr_styled:preview/current_models"),
                                  "Current Models",
                                  applied.settings().models().toString()),
                              new GraphicSceneData.Fact(
                                  DocumentId.parse("lootr_styled:preview/current_artwork"),
                                  "Current Artwork",
                                  applied.settings().artwork().toString()));
                      return new GraphicScenePreparation.Ready(
                          new GraphicSceneData(
                              request.stamp(), scene, GraphicCamera.STANDARD, facts));
                    }));
  }
}
