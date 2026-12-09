package design.inherent.lootr_styled.client;

import design.inherent.lootr_styled.resources.PreviewPlayback;
import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.minecraft.client.*;
import design.inherent.reform.minecraft.client.ui.*;
import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.ViewStateKey;
import design.inherent.reform.presentation.graphics.*;
import design.inherent.reform.presentation.ui.*;
import design.inherent.reform.value.ValueTypes;
import java.util.*;
import net.minecraft.network.chat.Component;

/**
 * Original subtree lifecycle, one ephemeral clock, and at most one detached evaluator per branch.
 */
final class StylePreviewPlayback implements UiMountLifecycle, AutoCloseable {
  private final UiScope scope;
  private final SubjectForms.Form<StyleGraphicSubject> subjects;
  private final UiLocal<String> status;
  private final UiLocal<Boolean> ready;

  private static final class Owned {
    final StyleChangingChest motion;
    boolean admitted;

    Owned(StyleChangingChest motion) {
      this.motion = motion;
    }
  }

  private final Map<String, Owned> motions = new LinkedHashMap<>();
  private final PreviewPlayback clock = new PreviewPlayback();
  private PreviewController.Composition<StyleGraphicSubject> composition;
  private StyleGraphicSubject previousSubject;
  private Map<String, GraphicFramePort> previousPorts = Map.of();
  private PreviewPlayback.Sample previousSample;
  private long activation, phase;
  private long lastFrameAt;
  private boolean playing, attached = true, closed;
  private boolean membershipRetry;
  private Map<String, GraphicFramePort> refusedPorts = Map.of();

  StylePreviewPlayback(UiScope scope, SubjectForms.Form<StyleGraphicSubject> subjects) {
    this.scope = scope;
    this.subjects = subjects;
    status =
        scope.local(
            new ViewStateKey<>(
                DocumentId.parse("lootr_styled:playback_status"), ValueTypes.text(1024)),
            "Paused.");
    ready =
        scope.local(
            new ViewStateKey<>(DocumentId.parse("lootr_styled:playback_ready"), ValueTypes.bool()),
            false);
    previousSubject = subjects.displayValue().snapshot().value();
    clock.lid(previousSubject.lid());
    scope.onRetire(this::close);
  }

  void bind(PreviewController.Composition<StyleGraphicSubject> composition) {
    if (this.composition != null)
      throw new IllegalStateException("Playback already has a composition");
    this.composition = composition;
  }

  long activation() {
    scope.requireCurrent();
    if (closed || !attached) throw new PolicyRefusal("preview.retired", "The preview is hidden");
    refreshSubject();
    return activation;
  }

  void install(String branch, StyleChangingChest motion, long expectedActivation) {
    scope.requireCurrent();
    if (closed || !attached || activation != expectedActivation) {
      motion.close();
      throw new PolicyRefusal("preview.retired", "The prepared preview's owner has retired");
    }
    if (!Set.of("current", "selected").contains(branch)) {
      motion.close();
      throw new IllegalArgumentException("Unknown preview branch");
    }
    var previous = motions.put(branch, new Owned(motion));
    if (previous != null) previous.motion.close();
  }

  ViewSpec content(PreviewPresentation presentation) {
    var chest =
        scope.derive(
            new ViewStateKey<>(DocumentId.parse("lootr_styled:playback_chest"), ValueTypes.bool()),
            List.of(subjects.value()),
            in -> in.value(subjects.value()).container() != StyleGraphicSubject.Container.BARREL);
    var controls =
        Views.column(
            "playback-controls",
            List.of(
                Views.actions(
                    "playback-actions",
                    List.of(
                        Views.action(
                            "play",
                            text("Play"),
                            text(
                                "Run the four-second reference cycle. This changes only the preview."),
                            command(true)),
                        Views.action(
                            "pause",
                            text("Pause"),
                            text(
                                "Hold the current preview pose. Changing Lid position also pauses playback."),
                            command(false)))),
                Views.text(
                    "playback-state", text("Playback"), UiText.from(status, Component::literal)),
                Views.text(
                    "playback-binding",
                    text(""),
                    text(
                        "Both previews share playback. Animated textures use their first frame."))));
    return Views.managed(
        "playback-owner",
        this,
        Views.column(
            "animated-preview",
            List.of(
                composition.content(presentation),
                Views.show(
                    "chest-playback",
                    chest,
                    ignored -> controls,
                    ignored -> Views.column("no-chest-playback", List.of())))));
  }

  private UiCommand<Void> command(boolean start) {
    return new UiCommand<>() {
      public List<UiRead<?>> dependencies() {
        return List.of(subjects.value(), subjects.presentation(), ready, status);
      }

      public UiAvailability availability() {
        if (subjects.value().snapshot().value().container() == StyleGraphicSubject.Container.BARREL)
          return UiAvailability.blocked("preview.no_hinge", "Barrels use the Barrel open control");
        if (playing == start)
          return UiAvailability.blocked(
              "preview.playback_state",
              start ? "Playback is already running" : "Playback is already paused");
        if (!ready.snapshot().value())
          return UiAvailability.blocked("preview.not_ready", "Wait for a prepared chest preview");
        return UiAvailability.READY;
      }

      public UiActionResult invoke(Void ignored) {
        var ready = availability();
        if (!ready.available()) return new UiActionResult.Refused(ready.report(), Optional.empty());
        // Cached readiness is presentation, not authority. Recheck the original actual ports
        // after entry, outside the cached command projection.
        var ports = composition.framePorts();
        if (ports.isEmpty()
            || ports.entrySet().stream().anyMatch(e -> !matches(e.getKey(), e.getValue())))
          return new UiActionResult.Refused(
              new PolicyRefusal(
                      "preview.not_ready",
                      "The prepared chest changed. Wait for its current preview before playing.")
                  .report(),
              Optional.empty());
        clearMembershipRetry();
        long now = System.nanoTime();
        if (start) clock.play(now);
        else clock.pause(now);
        playing = start;
        setStatus(
            start
                ? "Playing the preview-only opening and closing cycle."
                : String.format(
                    Locale.ROOT, "Paused at lid position %.2f.", clock.sample(now).lid()));
        previousSample = null;
        return new UiActionResult.Applied();
      }
    };
  }

  private boolean matches(String branch, GraphicFramePort port) {
    var motion = motions.get(branch);
    return motion != null && motion.motion.stamp().equals(port.stamp()) && !port.state().closed();
  }

  private StyleGraphicSubject refreshSubject() {
    var subject = subjects.displayValue().snapshot().value();
    if (!subject.equals(previousSubject)) {
      boolean resourcesChanged =
          subject.container() != previousSubject.container()
              || subject.looted() != previousSubject.looted()
              || subject.open() != previousSubject.open();
      if (resourcesChanged) {
        for (var owner : motions.values()) owner.motion.close();
        motions.clear();
        activation = Math.incrementExact(activation);
      }
      clock.lid(subject.lid());
      playing = false;
      previousSubject = subject;
      previousSample = null;
      clearMembershipRetry();
      setStatus("Paused at the manual lid position.");
    }
    return subject;
  }

  @Override
  public void update() {
    if (closed) return;
    attached = true;
    var subject = refreshSubject();
    var publication = composition.state();
    if (!publication.disclosure().allowed()
        || !(publication.snapshot()
            instanceof UiObservation.Available<PreviewCompositionState> observed)) {
      if (ready.snapshot().value()) ready.replace(false);
      if (playing) clock.pause(System.nanoTime());
      playing = false;
      previousPorts = Map.of();
      previousSample = null;
      clearMembershipRetry();
      setStatus("Playback paused while its preview resources are unavailable.");
      // The composition retains each exact request's retirement authority. Keep detached data
      // charged until its port is observed retired/replaced, or this subtree is suspended.
      return;
    }
    var ports = composition.framePorts();
    var states = observed.value();
    motions
        .entrySet()
        .removeIf(
            entry -> {
              var port = ports.get(entry.getKey());
              var branch =
                  states.branches().stream()
                      .filter(b -> b.key().equals(entry.getKey()))
                      .findFirst();
              boolean preparing =
                  branch.isPresent()
                      && switch (branch.orElseThrow().preparation().phase()) {
                        case DEBOUNCING, WAITING_INSPECTION, QUEUED, PREPARING -> true;
                        default -> false;
                      };
              var owner = entry.getValue();
              boolean same = port != null && owner.motion.stamp().equals(port.stamp());
              if (same) owner.admitted = true;
              boolean terminal =
                  branch.isPresent()
                      && switch (branch.orElseThrow().preparation().phase()) {
                        case CLOSED, UNAVAILABLE, REFUSED, FAILED, CANCELLED, STALE -> true;
                        default -> false;
                      };
              boolean hidden =
                  branch.isPresent()
                      && branch.orElseThrow().visibility()
                          == PreviewCompositionState.Visibility.EQUAL_HIDDEN;
              boolean retired =
                  hidden
                      || terminal
                      || (same && port.state().closed())
                      || (owner.admitted && !same && !preparing);
              if (retired) owner.motion.close();
              return retired;
            });
    boolean available =
        subject.container() != StyleGraphicSubject.Container.BARREL
            && !ports.isEmpty()
            && ports.entrySet().stream().allMatch(e -> matches(e.getKey(), e.getValue()));
    if (ready.snapshot().value() != available) ready.replace(available);
    if (ports.isEmpty() || subject.container() == StyleGraphicSubject.Container.BARREL) {
      clearMembershipRetry();
      if (playing) {
        clock.pause(System.nanoTime());
        playing = false;
        setStatus("Playback paused because its prepared source changed or became unavailable.");
      }
      previousPorts = Map.of();
      return;
    }
    if (ports.entrySet().stream().anyMatch(e -> !matches(e.getKey(), e.getValue()))) return;
    long now = System.nanoTime();
    if (membershipRetry && now - lastFrameAt < 50_000_000L) return;
    // A metadata refresh is not another animation tick. Keep sampling bounded even when several
    // native callbacks reconcile this subtree before the next rendered frame.
    if (playing
        && previousSample != null
        && ports.equals(previousPorts)
        && now - lastFrameAt < 50_000_000L) return;
    var sample = clock.sample(now);
    if (!membershipRetry && sample.equals(previousSample) && ports.equals(previousPorts)) return;
    GraphicMesh.Bounds bounds = null;
    for (var key : ports.keySet())
      bounds = StyleChangingChest.union(bounds, motions.get(key).motion.bounds());
    var frames = new LinkedHashMap<String, GraphicFrame>();
    var leases = new ArrayList<StyleChangingChest.Frame>();
    try {
      long next = Math.incrementExact(phase);
      for (var entry : ports.entrySet()) {
        var frame = motions.get(entry.getKey()).motion.frame(sample, bounds);
        leases.add(frame);
        frames.put(entry.getKey(), new GraphicFrame(entry.getValue().stamp(), next, frame.mesh()));
      }
      var result = composition.offerFrames(new PreviewFrameBatch(next, frames));
      phase = next;
      lastFrameAt = now;
      if (result.admission() == GraphicFrameQueue.Admission.REFUSED) {
        var currentPorts = composition.framePorts();
        if (canResampleMembership(result, ports, currentPorts, refusedPorts)) {
          membershipRetry = true;
          refusedPorts = Map.copyOf(currentPorts);
        } else {
          membershipRetry = false;
          clock.pause(System.nanoTime());
          playing = false;
          setStatus("Playback paused: " + result.report().issues().getFirst().fallback());
        }
      } else clearMembershipRetry();
      // A refused sample is never restamped or reused. Keeping these observations preserves
      // normal pacing; a changed port set admits fresh sampling on a later owner update.
      previousSample = sample;
      previousPorts = ports;
    } catch (PolicyRefusal refused) {
      clearMembershipRetry();
      clock.pause(System.nanoTime());
      playing = false;
      setStatus("Playback stopped: " + refused.getMessage());
      previousSample = sample;
      previousPorts = ports;
    } finally {
      for (var lease : leases) lease.close();
    }
  }

  /** One later resample per current port basis; cached/persistent refusals remain failures. */
  static boolean canResampleMembership(
      PreviewFrameBatch.Outcome outcome,
      Map<String, ?> sampled,
      Map<String, ?> current,
      Map<String, ?> previousRefusal) {
    var supported = Set.of("current", "selected");
    return outcome.admission() == GraphicFrameQueue.Admission.REFUSED
        && outcome.report().complete()
        && !outcome.report().issues().isEmpty()
        && outcome.report().issues().stream()
            .allMatch(
                issue ->
                    issue.severity() == design.inherent.reform.validation.Issue.Severity.ERROR
                        && issue.code().equals("preview.frame_branches"))
        && sampled.containsKey("current")
        && current.containsKey("current")
        && sampled.get("current") == current.get("current")
        && supported.containsAll(sampled.keySet())
        && supported.containsAll(current.keySet())
        && !current.equals(previousRefusal);
  }

  private void clearMembershipRetry() {
    membershipRetry = false;
    refusedPorts = Map.of();
  }

  private void setStatus(String message) {
    if (!status.snapshot().value().equals(message)) status.replace(message);
  }

  @Override
  public void suspend() {
    if (closed) return;
    attached = false;
    clearMembershipRetry();
    activation = Math.incrementExact(activation);
    if (playing) clock.pause(System.nanoTime());
    playing = false;
    for (var motion : motions.values()) motion.motion.close();
    motions.clear();
    previousPorts = Map.of();
    previousSample = null;
  }

  @Override
  public void close() {
    if (closed) return;
    suspend();
    closed = true;
    clock.retire();
  }

  private static UiText text(String value) {
    return UiText.of(Component.literal(value));
  }
}
