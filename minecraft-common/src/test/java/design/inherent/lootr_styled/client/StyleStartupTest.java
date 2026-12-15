package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.reform.owner.OwnerContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

final class StyleStartupTest {
  static final class Fixture implements AutoCloseable {
    final OwnerContext context =
        new OwnerContext(Runnable::run, Runnable::run, () -> {}, OwnerContext.Limits.STANDARD);
    final AtomicReference<StyleApplication.Source> source =
        new AtomicReference<>(new StyleApplication.Source("saved", true));
    final AtomicReference<Optional<StyleStartup.Publication>> published =
        new AtomicReference<>(Optional.empty());
    final List<String> reloads = new ArrayList<>();
    final List<StyleApplication.Publication> accepted = new ArrayList<>();
    final StyleStartup startup =
        new StyleStartup(context, source::get, published::get, accepted::add, reloads::add);

    void publish(String revision, boolean qualified, boolean complete, boolean failed) {
      published.set(
          Optional.of(
              new StyleStartup.Publication(
                  new StyleApplication.Publication(
                      Optional.of(UUID.randomUUID()),
                      Optional.ofNullable(revision),
                      qualified,
                      List.of()),
                  complete,
                  failed)));
    }

    @Override
    public void close() {
      context.close();
    }
  }

  @Test
  void matchingInitialLoadWaitsForNativeCompletionWithoutRequestingReload() {
    try (var f = new Fixture()) {
      f.startup.ready(Optional.of("saved"));
      f.publish("saved", true, false, false);
      f.startup.tick(false);
      assertTrue(f.reloads.isEmpty());
      assertTrue(f.accepted.isEmpty());
      f.publish("saved", true, true, false);
      f.startup.tick(false);
      assertEquals(1, f.accepted.size());
      f.startup.tick(false);
      assertEquals(1, f.accepted.size());
      assertTrue(f.reloads.isEmpty());
    }
  }

  @Test
  void missingDefaultsRequireOnlyOneCorrectionAfterSuccessfulInitialLoad() {
    try (var f = new Fixture()) {
      f.publish(null, false, false, false);
      f.startup.ready(Optional.of("saved"));
      f.startup.tick(false);
      assertTrue(f.reloads.isEmpty());
      f.publish(null, false, true, false);
      f.startup.tick(false);
      f.startup.tick(false);
      assertEquals(List.of("saved"), f.reloads);
      assertTrue(f.accepted.isEmpty());
    }
  }

  @Test
  void initializationMayFinishAfterTheInitialLoad() {
    try (var f = new Fixture()) {
      f.publish("saved", true, true, false);
      f.startup.tick(false);
      assertTrue(f.accepted.isEmpty());
      f.startup.ready(Optional.of("saved"));
      f.startup.tick(false);
      assertEquals(1, f.accepted.size());
      assertTrue(f.reloads.isEmpty());
    }
  }

  @Test
  void failureFallbackInvalidDriftAndExplicitOperationsNeverTriggerAutomaticReload() {
    for (int scenario = 0; scenario < 6; scenario++) {
      try (var f = new Fixture()) {
        f.startup.ready(Optional.of("saved"));
        f.publish(scenario == 1 ? "saved" : "old", scenario != 1, true, scenario == 0);
        if (scenario == 2) f.source.set(new StyleApplication.Source("saved", false));
        if (scenario == 3) f.source.set(new StyleApplication.Source("newer", true));
        if (scenario == 5) f.context.close();
        f.startup.tick(scenario == 4);
        assertTrue(f.reloads.isEmpty(), "scenario " + scenario);
        assertTrue(f.accepted.isEmpty(), "scenario " + scenario);
      }
    }
  }

  @Test
  void laterExplicitOperationWinsOverAnInFlightStartupObservation() {
    var workers = new ArrayList<Runnable>();
    try (var context =
        new OwnerContext(Runnable::run, workers::add, () -> {}, OwnerContext.Limits.STANDARD)) {
      var reloads = new ArrayList<String>();
      var publication =
          new StyleStartup.Publication(
              new StyleApplication.Publication(
                  Optional.of(UUID.randomUUID()), Optional.empty(), false, List.of()),
              true,
              false);
      var startup =
          new StyleStartup(
              context,
              () -> new StyleApplication.Source("saved", true),
              () -> Optional.of(publication),
              ignored -> fail("No startup adoption"),
              reloads::add);
      startup.ready(Optional.of("saved"));
      startup.tick(false);
      assertEquals(1, workers.size());
      startup.tick(true);
      workers.removeFirst().run();
      assertTrue(reloads.isEmpty());
    }
  }

  @Test
  void unreadableSourceAndReplacedGenerationCannotBeAcknowledgedOrReloaded() {
    try (var f = new Fixture()) {
      f.publish("old", true, true, false);
      var startup =
          new StyleStartup(
              f.context,
              () -> {
                f.publish("saved", true, true, false);
                return f.source.get();
              },
              f.published::get,
              f.accepted::add,
              f.reloads::add);
      startup.ready(Optional.of("saved"));
      startup.tick(false);
      assertTrue(f.reloads.isEmpty());
      assertTrue(f.accepted.isEmpty());
      var unreadable =
          new StyleStartup(
              f.context,
              () -> {
                throw new java.io.IOException("No source");
              },
              f.published::get,
              f.accepted::add,
              f.reloads::add);
      unreadable.ready(Optional.of("saved"));
      unreadable.tick(false);
      unreadable.tick(false);
      assertTrue(f.reloads.isEmpty());
      assertTrue(f.accepted.isEmpty());
    }
  }
}
