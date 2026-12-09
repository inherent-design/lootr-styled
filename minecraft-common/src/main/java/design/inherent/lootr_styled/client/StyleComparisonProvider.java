package design.inherent.lootr_styled.client;

import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.lootr_styled.resources.AppliedAppearance;
import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.minecraft.client.*;
import design.inherent.reform.presentation.graphics.*;
import design.inherent.reform.reference.ReferenceStamp;
import design.inherent.reform.validation.Issue;
import design.inherent.reform.validation.ValidationReport;
import design.inherent.reform.value.ValueType;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionStage;

/** Applied A and captured candidate B share one admission, camera, renderer family, and ledger. */
final class StyleComparisonProvider
    implements ClientCapturedGraphicProvider<ClientSettings, StyleGraphicSubject> {
  private final StyleGraphicProvider selected;
  private final GraphicLimits limits;

  StyleComparisonProvider(GraphicLimits limits) {
    this.limits = limits;
    selected = new StyleGraphicProvider(limits);
  }

  public DocumentId id() {
    return selected.id();
  }

  public ValueType<StyleGraphicSubject> subjectType() {
    return selected.subjectType();
  }

  public GraphicLimits limits() {
    return limits;
  }

  public ReferenceStamp resourceStamp() {
    return selected.resourceStamp();
  }

  public CompletionStage<GraphicScenePreparation> prepareCaptured(
      CapturedGraphicRequest<ClientSettings, StyleGraphicSubject> request, ClientGraphicWork work) {
    return work.onClient(
            () -> {
              var pack =
                  NativeUi.activePack()
                      .filter(value -> value.id().equals(request.stamp().resources().snapshot()));
              return pack.flatMap(GeneratedPack::preparation)
                  .flatMap(ClientRuntime.Preparation::appliedPreview);
            })
        .thenCompose(
            applied -> {
              if (applied.isEmpty())
                return java.util.concurrent.CompletableFuture.completedFuture(
                    new GraphicScenePreparation.Unavailable(
                        new ValidationReport(
                            List.of(
                                Issue.error(
                                    "lootr_styled.preview.current_unavailable",
                                    FieldPath.ROOT,
                                    "Current appearance preview is unavailable. Inspect resource details; the applied appearance is unchanged.")),
                            true)));
              return selected
                  .prepareCaptured(request, work, applied.orElseThrow())
                  .thenCompose(
                      result -> {
                        if (!(result.preparation() instanceof GraphicScenePreparation.Ready ready))
                          return java.util.concurrent.CompletableFuture.completedFuture(
                              result.preparation());
                        return work.onWorker(
                            () -> {
                              var candidate = ready.graphic().scene();
                              var current =
                                  result.matchesAppliedInputs()
                                      ? candidate
                                      : prepareCurrent(
                                          applied.orElseThrow(), request.subject(), work, limits);
                              boolean same =
                                  result.matchesAppliedInputs()
                                      || StyleSceneComparison.equivalent(current, candidate);
                              var panes = new ArrayList<StyleSceneClip.Pane>();
                              panes.add(
                                  new StyleSceneClip.Pane(
                                      "A: Current appearance", List.of(current)));
                              if (!same)
                                panes.add(
                                    new StyleSceneClip.Pane(
                                        "B: Selected appearance", List.of(candidate)));
                              var facts = new ArrayList<>(ready.graphic().facts());
                              facts.add(
                                  fact(
                                      "current_scene_reused",
                                      "Shared comparison input",
                                      result.matchesAppliedInputs()
                                          ? "Current and selected inputs match exactly; one scene is prepared"
                                          : "Inputs differ; prepared appearances are compared"));
                              facts.add(
                                  fact(
                                      "comparison",
                                      "Comparison",
                                      same
                                          ? "Current and selected appearances match; B is hidden"
                                          : "A is applied; B is the selected preview. Previewing does not save or apply."));
                              facts.add(
                                  fact(
                                      "current_models",
                                      "Current Models",
                                      applied.orElseThrow().settings().models().toString()));
                              facts.add(
                                  fact(
                                      "current_artwork",
                                      "Current Artwork",
                                      applied.orElseThrow().settings().artwork().toString()));
                              work.checkpoint();
                              return (GraphicScenePreparation)
                                  new NativeGraphicContribution<>(
                                      StyleNativePreview.INSTANCE,
                                      new StyleSceneClip(panes).encode(),
                                      request.stamp(),
                                      GraphicCamera.STANDARD,
                                      facts);
                            });
                      });
            });
  }

  static GraphicScene prepareCurrent(
      AppliedAppearance applied,
      StyleGraphicSubject subject,
      ClientGraphicWork work,
      GraphicLimits limits)
      throws Exception {
    Runnable checkpoint = work::checkpoint;
    StylePreviewMesh mesh;
    if (subject.container() == StyleGraphicSubject.Container.BARREL) {
      var input = applied.barrel(subject.looted(), subject.open());
      mesh =
          StylePreviewMesh.convert(
              NativeBarrelPreview.bake(input, work.ledger(), checkpoint),
              limits,
              texture -> StyleStillMaterials.material(texture, GraphicMaterial.Alpha.OPAQUE),
              checkpoint);
    } else {
      var input =
          applied.chest(
              subject.container() == StyleGraphicSubject.Container.TRAPPED_CHEST,
              subject.looted(),
              subject.lid());
      mesh =
          StylePreviewMesh.chest(
              input,
              NativeChestPreview.prepare(input, limits, checkpoint).mesh(),
              limits,
              texture -> StyleStillMaterials.material(texture, GraphicMaterial.Alpha.OPAQUE),
              checkpoint);
    }
    var scene =
        StyleStillMaterials.classify(
            mesh.prepare(work.ledger(), StyleGraphicProvider.METADATA, checkpoint),
            limits,
            checkpoint);
    return StyleReferenceLighting.prepare(scene, limits, checkpoint).scene();
  }

  private static GraphicSceneData.Fact fact(String id, String title, String value) {
    return new GraphicSceneData.Fact(DocumentId.parse("lootr_styled:preview/" + id), title, value);
  }
}
