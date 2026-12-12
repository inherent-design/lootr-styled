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
          FieldPath.ROOT.field("freshObjects"),
          FieldPath.ROOT.field("potTextures"));

  private StyleEntryFacts() {}

  static ClientEntryFacts describe(
      FieldPath path,
      EditorActor.View<ClientSettings> view,
      StyleApplication.Result application,
      boolean reloading,
      Optional<String> observedSavedRevision,
      Optional<String> appliedRevision) {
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
    return new ClientEntryFacts(
        facts, status(path, view, application, reloading, observedSavedRevision, appliedRevision));
  }

  private static Optional<ClientEntryFacts.Status> status(
      FieldPath path,
      EditorActor.View<ClientSettings> view,
      StyleApplication.Result application,
      boolean reloading,
      Optional<String> observedSavedRevision,
      Optional<String> appliedRevision) {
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
      case UNKNOWN:
        if (application.code() != StyleApplication.Code.NOT_RELOADED)
          return status(
              ClientEntryFacts.State.UNKNOWN,
              "Reload outcome unknown",
              application.message() + " Inspect resources and the saved settings before retrying.");
        break;
      default:
        break;
    }
    if (view.changedAt(path))
      return status(
          ClientEntryFacts.State.PENDING_APPLICATION,
          "Unsaved changes",
          "This setting has unsaved changes. Save settings, then reload resources to use it.");
    if (observedSavedRevision.isEmpty() || view.snapshot().isEmpty())
      return status(
          ClientEntryFacts.State.UNKNOWN,
          "Saved state not confirmed",
          "No valid saved settings were observed. Inspect the saved settings before retrying.");
    if (!observedSavedRevision.orElseThrow().equals(view.snapshot().orElseThrow().sourceRevision()))
      return status(
          ClientEntryFacts.State.UNKNOWN,
          "Saved source changed",
          "The settings file changed since this editor read it. Inspect resources and reload the saved settings before continuing.");
    if (appliedRevision.isPresent()) {
      if (appliedRevision.equals(observedSavedRevision)) return Optional.empty();
      return status(
          ClientEntryFacts.State.PENDING_APPLICATION,
          "Saved; reload needed",
          "These saved settings have not been confirmed in the loaded resources. Reload resources to use them.");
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
