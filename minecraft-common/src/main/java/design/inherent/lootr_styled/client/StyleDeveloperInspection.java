package design.inherent.lootr_styled.client;

import design.inherent.reform.minecraft.client.ClientDestination;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientUiInspectionSnapshot;
import design.inherent.reform.presentation.DestinationId;
import design.inherent.reform.presentation.FormTarget;
import design.inherent.reform.presentation.ui.UiInspectionSnapshot;
import java.util.Optional;

/** Read-only targets from the existing workspace; inspection never opens a document. */
final class StyleDeveloperInspection {
  private StyleDeveloperInspection() {}

  static void show(ClientEditingWorkflow workflow) {
    workflow.showDeveloperInspection(limits -> capture(workflow, limits));
  }

  private static Optional<ClientUiInspectionSnapshot> capture(
      ClientEditingWorkflow workflow, UiInspectionSnapshot.Limits limits) {
    var destination = workflow.navigation().current().orElse(null);
    if (destination instanceof ClientDestination.View view
        && view.id().equals(new DestinationId(StyleWorkspace.PROFILES))) {
      return workflow.componentInspection(view.id(), limits);
    }
    if (!(destination instanceof ClientDestination.Placement placement)
        || !placement.id().equals(new DestinationId(StyleWorkspace.APPEARANCE))) {
      return Optional.empty();
    }
    // editor(...) may open a document. Admit that lookup only for an already retained live editor.
    boolean retained =
        workflow.documents().stream()
            .anyMatch(
                document ->
                    document.document().equals(StyleSettingsStore.DEFINITION.id())
                        && document.opened()
                        && document.available());
    if (!retained) return Optional.empty();
    return workflow
        .editor(StyleSettingsStore.DEFINITION)
        .form()
        .componentInspection(new FormTarget.Section("group:selection"), limits);
  }
}
