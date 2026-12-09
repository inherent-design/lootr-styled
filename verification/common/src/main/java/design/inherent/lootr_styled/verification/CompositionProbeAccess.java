package design.inherent.lootr_styled.verification;

import design.inherent.reform.minecraft.client.ClientGraphicHost;
import design.inherent.reform.minecraft.client.PreviewController;

/** Passive reference to the production composition, never another controller or mount. */
public final class CompositionProbeAccess {
  private static ClientGraphicHost host;
  private static PreviewController.Composition<?> composition;
  private static Object playback;
  private static PreviewController<?, ?> draftController;
  private static com.google.gson.JsonArray entryEvents = new com.google.gson.JsonArray();
  private static com.google.gson.JsonArray resamples = new com.google.gson.JsonArray();

  private CompositionProbeAccess() {}

  public static void capture(Object preview, ClientGraphicHost owner) {
    try {
      var accessor = preview.getClass().getDeclaredMethod("composition");
      accessor.setAccessible(true);
      if (owner != host) {
        resamples = new com.google.gson.JsonArray();
        entryEvents = new com.google.gson.JsonArray();
      }
      composition = (PreviewController.Composition<?>) accessor.invoke(preview);
      var draft = preview.getClass().getDeclaredMethod("edited");
      draft.setAccessible(true);
      draftController = (PreviewController<?, ?>) draft.invoke(preview);
      var motion = preview.getClass().getDeclaredMethod("playback");
      motion.setAccessible(true);
      playback = motion.invoke(preview);
      host = owner;
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Cannot observe the actual production composition", failure);
    }
  }

  static PreviewController.Composition<?> current(ClientGraphicHost owner) {
    return owner == host ? composition : null;
  }

  static void clear() {
    host = null;
    composition = null;
    playback = null;
    draftController = null;
    entryEvents = new com.google.gson.JsonArray();
    resamples = new com.google.gson.JsonArray();
  }

  public static void noteResample(
      design.inherent.reform.minecraft.client.PreviewFrameBatch.Outcome outcome,
      java.util.Map<String, ?> sampled,
      java.util.Map<String, ?> current,
      java.util.Map<String, ?> previousRefusal,
      boolean accepted) {
    if (playback == null || resamples.size() >= 32) return;
    var event = new com.google.gson.JsonObject();
    event.addProperty("refusedPhase", outcome.phase());
    event.addProperty("admission", outcome.admission().toString());
    event.addProperty("resampleAllowed", accepted);
    event.addProperty("complete", outcome.report().complete());
    event.addProperty("sameRefusedBasis", current.equals(previousRefusal));
    event.addProperty("baselineSame", sampled.get("current") == current.get("current"));
    event.addProperty("sameMemberSet", sampled.keySet().equals(current.keySet()));
    var before = new com.google.gson.JsonArray();
    sampled.keySet().stream().sorted().forEach(before::add);
    var after = new com.google.gson.JsonArray();
    current.keySet().stream().sorted().forEach(after::add);
    event.add("sampled", before);
    event.add("current", after);
    var codes = new com.google.gson.JsonArray();
    outcome.report().issues().forEach(issue -> codes.add(issue.code()));
    event.add("codes", codes);
    resamples.add(event);
  }

  static com.google.gson.JsonArray resamples() {
    return resamples.deepCopy();
  }

  static design.inherent.lootr_styled.resources.PreviewPlayback.Sample sample() {
    if (playback == null) return null;
    try {
      var field = playback.getClass().getDeclaredField("previousSample");
      field.setAccessible(true);
      return (design.inherent.lootr_styled.resources.PreviewPlayback.Sample) field.get(playback);
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException(
          "Cannot observe the original submitted playback phase", failure);
    }
  }

  public static void noteEntryEvent(
      Object controller, String event, design.inherent.reform.owner.PolicyRefusal refused) {
    if (controller != draftController || entryEvents.size() >= 64) return;
    var row = new com.google.gson.JsonObject();
    row.addProperty("event", event);
    try {
      for (String name :
          java.util.List.of(
              "mounted", "activated", "pending", "explicitRequired", "entryDemand", "input")) {
        var field = PreviewController.class.getDeclaredField(name);
        field.setAccessible(true);
        row.addProperty(name, String.valueOf(field.get(controller)));
      }
      if (refused != null) row.addProperty("report", String.valueOf(refused.report()));
      if (entryEvents.isEmpty() || !entryEvents.get(entryEvents.size() - 1).equals(row))
        entryEvents.add(row);
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Cannot passively observe first-entry event", failure);
    }
  }

  static com.google.gson.JsonArray entryEvents() {
    return entryEvents.deepCopy();
  }

  static com.google.gson.JsonObject draftControllerState() {
    var result = new com.google.gson.JsonObject();
    if (draftController == null) return result;
    try {
      for (String name :
          java.util.List.of(
              "input",
              "activated",
              "pending",
              "explicitRequired",
              "entryDemand",
              "mounted",
              "privateBasis")) {
        var field = PreviewController.class.getDeclaredField(name);
        field.setAccessible(true);
        result.addProperty(name, String.valueOf(field.get(draftController)));
      }
      var disclosureField = PreviewController.class.getDeclaredField("statusDisclosure");
      disclosureField.setAccessible(true);
      var disclosure =
          (design.inherent.reform.presentation.ui.UiDisclosure)
              disclosureField.get(draftController);
      result.addProperty("statusDisclosureRefusal", String.valueOf(disclosure.refusal()));
      var input = PreviewController.class.getDeclaredMethod("currentInput");
      input.setAccessible(true);
      try {
        result.addProperty("currentInput", String.valueOf(input.invoke(draftController)));
      } catch (java.lang.reflect.InvocationTargetException refused) {
        var cause = refused.getCause();
        result.addProperty("currentInputRefusal", String.valueOf(cause));
        if (cause instanceof design.inherent.reform.owner.PolicyRefusal policy)
          result.addProperty("currentInputReport", String.valueOf(policy.report()));
        else throw refused;
      }
      return result;
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException(
          "Cannot observe original draft-controller input admission", failure);
    }
  }

  static com.google.gson.JsonObject playbackState() {
    var result = new com.google.gson.JsonObject();
    if (playback == null) return result;
    try {
      for (String name :
          java.util.List.of("playing", "attached", "closed", "activation", "phase")) {
        var field = playback.getClass().getDeclaredField(name);
        field.setAccessible(true);
        result.addProperty(name, String.valueOf(field.get(playback)));
      }
      var ownedField = playback.getClass().getDeclaredField("motions");
      ownedField.setAccessible(true);
      var owners = (java.util.Map<?, ?>) ownedField.get(playback);
      var motionOwners = new com.google.gson.JsonObject();
      for (var entry : owners.entrySet()) {
        var owned = entry.getValue();
        var motionField = owned.getClass().getDeclaredField("motion");
        motionField.setAccessible(true);
        var motion = motionField.get(owned);
        var stamp = motion.getClass().getDeclaredMethod("stamp");
        stamp.setAccessible(true);
        motionOwners.addProperty(
            String.valueOf(entry.getKey()), String.valueOf(stamp.invoke(motion)));
      }
      result.add("motionOwners", motionOwners);
      var field = playback.getClass().getDeclaredField("status");
      field.setAccessible(true);
      var read = (design.inherent.reform.presentation.ui.UiRead<?>) field.get(playback);
      result.addProperty("status", String.valueOf(read.snapshot().value()));
      return result;
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Cannot observe original playback state", failure);
    }
  }

  static com.google.gson.JsonObject subjectState() {
    try {
      var field = composition.getClass().getDeclaredField("subjects");
      field.setAccessible(true);
      var form =
          (design.inherent.reform.minecraft.client.ui.SubjectForms.Form<?>) field.get(composition);
      var result = new com.google.gson.JsonObject();
      var subject = form.value().snapshot().value();
      var container = subject.getClass().getDeclaredMethod("container");
      container.setAccessible(true);
      result.addProperty("container", String.valueOf(container.invoke(subject)));
      for (var entry :
          java.util.Map.of("accepted", form.value(), "displayed", form.displayValue()).entrySet()) {
        var value = entry.getValue().snapshot().value();
        var lid = value.getClass().getDeclaredMethod("lid");
        lid.setAccessible(true);
        result.addProperty(entry.getKey(), (Number) lid.invoke(value));
      }
      result.addProperty("gesture", form.presentation().snapshot().value().control().isPresent());
      return result;
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Cannot observe the original subject proposal", failure);
    }
  }
}
