package design.inherent.lootr_styled.client;

import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientEditor;
import design.inherent.reform.minecraft.client.ClientForm;
import design.inherent.reform.minecraft.client.ClientWorkflowLayout;
import design.inherent.reform.operation.DocumentActions;
import design.inherent.reform.operation.OperationDescriptor;
import design.inherent.reform.operation.OperationScope;
import design.inherent.reform.owner.CommitReceipt;
import design.inherent.reform.owner.OwnerContext;
import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.FormSelection;
import design.inherent.reform.value.ValueTypes;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Retained shared forms plus one owner-bound asynchronous save/reload operation. */
final class StyleWorkflow implements AutoCloseable {
  private final OperationScope scope;
  private final StyleApplication application;
  private ClientEditingWorkflow workflow;

  StyleWorkflow(Screen parent, ClientForm form, StyleOperations operations, OwnerContext context) {
    application = operations.application();
    var access = context.access(this::isOpen, this::isOpen);
    scope = new OperationScope(context, access, OperationScope.Limits.STANDARD);
    var save =
        new OperationDescriptor<StyleOperations.Signal, StyleOperations.Outcome>(
            DocumentId.parse("lootr_styled:save_reload"),
            ValueTypes.enumeration(StyleOperations.Signal.class),
            OwnerContext.Right.WRITE,
            Set.of(OperationDescriptor.Effect.PERSIST, OperationDescriptor.Effect.APPLY),
            Set.of(OperationDescriptor.EntryPoint.GUI),
            Optional.of(StyleSettingsStore.DEFINITION.id()));
    scope.register(
        save,
        (execution, request) ->
            workflow
                .openEditor(form.route())
                .thenCompose(editor ->
                    DocumentActions.result(
                            editor.actions().ensureLoaded(OperationDescriptor.EntryPoint.GUI))
                        .thenCompose(loaded ->
                            context.onOwner(() -> {
                              requireSubmission(editor);
                              execution.checkpoint();
                              return editor.actions().commit(OperationDescriptor.EntryPoint.GUI);
                            }))
                        .thenCompose(DocumentActions::result))
                .thenCompose(committed ->
                    context
                        .onOwner(() -> {
                          var receipt = committed.receipt();
                          if (receipt.isEmpty()
                              || !receipt.orElseThrow().acknowledgesBaseline()
                              || receipt.orElseThrow().savedRevision().isEmpty()) {
                            return CompletableFuture.completedStage(
                                new StyleOperations.Outcome(
                                    "Settings were not confirmed saved",
                                    receipt.map(value -> (CommitReceipt<?>) value),
                                    Optional.empty(),
                                    List.of("Review the settings result before retrying.")));
                          }
                          var saved = receipt.orElseThrow();
                          return operations
                              .application()
                              .reload(saved.savedRevision(), execution::checkpoint)
                              .thenApply(applied ->
                                  StyleOperations.Outcome.application(
                                      StyleSaveSummary.describe(
                                          saved.persistence(), applied.state()),
                                      Optional.of(saved),
                                      applied));
                        })
                        .thenCompose(stage -> stage)));
    scope.freeze();
    var saveAction =
        new ClientWorkflowLayout.Action<>(
            save.id(),
            Component.literal("Save and reload resources"),
            Component.literal("Save this draft and reload resources."),
            this::blocked,
            () ->
                scope.submit(save, OperationDescriptor.EntryPoint.GUI, StyleOperations.Signal.RUN),
            this::isOpen,
            StyleOperations::describe);
    var layout = layout(form.route(), saveAction, operations::action);
    workflow =
        ClientEditingWorkflow.open(
            parent,
            List.of(form),
            layout,
            StyleWorkspace.presentation(
                form.route(), () -> workflow.graphics(StyleWorkspace.PREVIEW_LIMITS, 2)));
  }

  static ClientWorkflowLayout layout(
      DocumentId route,
      ClientWorkflowLayout.Action<?> saveAction,
      Function<StyleOperations.Action, ClientWorkflowLayout.Action<?>> action) {
    var placement =
        new ClientWorkflowLayout.Placement(
            StyleWorkspace.APPEARANCE,
            route,
            Component.literal("Appearance"),
            new FormSelection.Fields(
                List.of(
                    FieldPath.ROOT.field("enabled"),
                    StyleProfileViews.MODELS.field(),
                    StyleProfileViews.ARTWORK.field(),
                    FieldPath.ROOT.field("potTextures"))));
    return new ClientWorkflowLayout(
        List.of(
            new ClientWorkflowLayout.Group(
                    List.of(StyleWorkspace.settings()),
                    List.of(placement),
                    List.of(
                        saveAction,
                        action.apply(StyleOperations.Action.RELOAD),
                        action.apply(StyleOperations.Action.RETRY),
                        action.apply(StyleOperations.Action.DETAILS)))
                .withNavigation(ClientWorkflowLayout.GroupNavigation.PAGE),
            new ClientWorkflowLayout.Group(
                    List.of(StyleWorkspace.freshObjects()),
                    List.of(
                        new ClientWorkflowLayout.Placement(
                            StyleWorkspace.FRESH_OBJECTS,
                            route,
                            Component.literal("Fresh Objects"),
                            new FormSelection.Subtree(FieldPath.ROOT.field("freshObjects")),
                            Component.literal("Fresh Animations + FA+Objects chest models."),
                            Set.of())),
                    List.of())
                .withNavigation(ClientWorkflowLayout.GroupNavigation.PAGE),
            new ClientWorkflowLayout.Group(
                    List.of(StyleWorkspace.profiles()),
                    List.of(),
                    List.of(
                        action.apply(StyleOperations.Action.EXPORT_ARTWORK),
                        action.apply(StyleOperations.Action.EXPORT_MODEL),
                        action.apply(StyleOperations.Action.FOLDER)))
                .withNavigation(ClientWorkflowLayout.GroupNavigation.PAGE)),
        List.of());
  }

  private void requireSubmission(ClientEditor<?> editor) {
    if (application.reloading())
      throw new PolicyRefusal("resources.busy", "Resource reload is running");
    if (!editor.canSubmit())
      throw new PolicyRefusal("settings.pending", "Finish or correct edits before saving.");
  }

  private Optional<Component> blocked() {
    if (!isOpen()) return Optional.of(Component.literal("Settings editor is closed"));
    if (scope.hasActiveOperations())
      return Optional.of(Component.literal("Save and reload is running"));
    if (application.reloading())
      return Optional.of(Component.literal("Resource reload is running"));
    var documents = workflow.documents();
    var document = documents.getFirst();
    if (!document.available()) return Optional.of(Component.literal("Settings unavailable"));
    if (document.busy()) return Optional.of(Component.literal("Settings are busy"));
    if (document.opened()) {
      try {
        requireSubmission(workflow.editor(document.document()));
      } catch (PolicyRefusal refused) {
        return Optional.of(Component.literal("Finish or correct edits before saving."));
      }
    }
    return Optional.empty();
  }

  boolean isOpen() {
    return workflow != null && workflow.isOpen();
  }

  ClientEditingWorkflow workflow() {
    return workflow;
  }

  @Override
  public void close() {
    Throwable failure = null;
    try {
      if (workflow != null && workflow.isOpen()) workflow.close();
    } catch (RuntimeException | Error failed) {
      failure = failed;
    }
    try {
      scope.close();
    } catch (RuntimeException | Error failed) {
      if (failure == null) failure = failed;
      else if (failure != failed) failure.addSuppressed(failed);
    }
    if (failure instanceof RuntimeException failed) throw failed;
    if (failure instanceof Error failed) throw failed;
  }
}
