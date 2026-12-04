package design.inherent.lootr_styled.client;

import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.minecraft.client.ClientEntryFacts;
import design.inherent.reform.minecraft.client.ClientEntryMetadata;
import design.inherent.reform.owner.EditorActor;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;

/** Cached observations of the original document and resource application; never a second writer. */
final class StyleEntryFacts {
  static final Set<FieldPath> PATHS =
      Set.of(
          FieldPath.ROOT.field("enabled"),
          FieldPath.ROOT.field("models"),
          FieldPath.ROOT.field("artwork"),
          FieldPath.ROOT.field("freshObjects"));

  private StyleEntryFacts() {}

  static ClientEntryFacts describe(
      FieldPath path,
      EditorActor.View<ClientSettings> view,
      StyleApplication.Result application,
      boolean reloading) {
    if (!PATHS.contains(path)) throw new IllegalArgumentException("Unknown appearance setting");
    var facts =
        List.of(
            ClientEntryFacts.applicability(
                ClientEntryFacts.Applicability.CLIENT,
                Component.literal(
                    "Changes appearance on this client; no server setting is changed.")),
            new ClientEntryFacts.Fact(
                ClientEntryMetadata.Kind.APPLICATION_REQUIREMENT,
                ClientEntryFacts.Icon.RELOAD,
                Component.literal("Reload resources"),
                Component.literal(
                    "Save settings, then reload resources to update appearance. Saving alone does not reload resources.")));
    return new ClientEntryFacts(facts, status(path, view, application, reloading));
  }

  private static Optional<ClientEntryFacts.Status> status(
      FieldPath path,
      EditorActor.View<ClientSettings> view,
      StyleApplication.Result application,
      boolean reloading) {
    if (reloading)
      return status(
          ClientEntryFacts.State.PENDING_APPLICATION,
          "Reloading resources",
          "The resource reload is still running. Its application is not confirmed yet.");
    switch (application.state()) {
      case FAILED:
        return status(
            ClientEntryFacts.State.FAILED,
            "Resource reload failed",
            application.message()
                + " Inspect resources before retrying; a confirmed save is retained.");
      case REFUSED:
        return status(
            ClientEntryFacts.State.UNAVAILABLE,
            "Resource reload unavailable",
            application.message() + " Inspect resources and the saved settings before retrying.");
      case CANCELLED:
        return status(
            ClientEntryFacts.State.UNKNOWN,
            "Reload outcome unknown",
            "Cancellation does not confirm rollback. Inspect resources and the saved settings before retrying.");
      default:
        break;
    }
    if (view.changedAt(path))
      return status(
          ClientEntryFacts.State.PENDING_APPLICATION,
          "Unsaved changes",
          "This draft differs from its captured saved value. Save settings, then reload resources to use it.");
    if (application.state() == StyleApplication.State.APPLIED
        && application.sourceRevision().isPresent()
        && view.snapshot().isPresent()) {
      if (application
          .sourceRevision()
          .orElseThrow()
          .equals(view.snapshot().orElseThrow().sourceRevision())) return Optional.empty();
      return status(
          ClientEntryFacts.State.PENDING_APPLICATION,
          "Reload required",
          "The current saved settings have not been confirmed in a resource reload.");
    }
    return status(
        ClientEntryFacts.State.UNKNOWN,
        "Reload not confirmed",
        "No matching successful resource reload is recorded. Inspect resources for the last reload result.");
  }

  private static Optional<ClientEntryFacts.Status> status(
      ClientEntryFacts.State state, String caption, String details) {
    return Optional.of(
        new ClientEntryFacts.Status(state, Component.literal(caption), Component.literal(details)));
  }
}
