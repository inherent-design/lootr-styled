package design.inherent.lootr_styled.resources;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

final class PreviewPlaybackTest {
  @Test
  void fractionalScrubAndElapsedTimePreserveContinuousLidPositions() {
    var clock = new PreviewPlayback();
    clock.lid(.35f);
    assertEquals(.35f, clock.sample(9_000_000_000L).lid(), 0.000001f);
    clock.play(10_000_000_000L);
    assertEquals(.375f, clock.sample(10_012_500_000L).lid(), 0.000001f);
    var between = clock.sample(10_012_500_000L);
    assertEquals(3, between.frame());
    assertEquals(4, between.nextFrame());
    assertEquals(.75f, between.blend(), 0.000001f);
    clock.pause(10_012_500_000L);
    assertEquals(.375f, clock.sample(20_000_000_000L).lid(), 0.000001f);
  }

  @Test
  void bothPanesObserveOneClockWithoutRepaintDrivenAdvancement() {
    var clock = new PreviewPlayback();
    assertEquals(new PreviewPlayback.Sample(0, 0, false), clock.sample(123));
    clock.play(1_000_000_000L);
    var a = clock.sample(1_250_000_000L);
    for (int i = 0; i < 1000; i++) assertEquals(a, clock.sample(1_250_000_000L));
    assertEquals(5, a.frame());
    assertEquals(.5f, a.lid());
    assertEquals(5, clock.sample(5_250_000_000L).frame());
    assertEquals(.5f, clock.sample(3_250_000_000L).lid());
    assertEquals(0, clock.sample(4_000_000_000L).lid());
  }

  @Test
  void pauseAndScrubPreserveTheActualHeldPoseUntilExplicitPlay() {
    var clock = new PreviewPlayback();
    clock.play(0);
    clock.pause(250_000_000L);
    assertEquals(new PreviewPlayback.Sample(5, .5f, false), clock.sample(9_000_000_000L));
    clock.play(10_000_000_000L);
    assertEquals(10, clock.sample(10_250_000_000L).frame());
    clock.lid(.3f);
    var scrubbed = clock.sample(20_000_000_000L);
    assertEquals(3, scrubbed.frame());
    assertEquals(4, scrubbed.nextFrame());
    assertEquals(.3f, scrubbed.lid(), 0.000001f);
    assertFalse(scrubbed.playing());
    assertThrows(IllegalArgumentException.class, () -> clock.lid(Float.NaN));
    assertThrows(IllegalArgumentException.class, () -> clock.lid(2));
    clock.retire();
    assertThrows(IllegalStateException.class, () -> clock.play(0));
    assertThrows(IllegalStateException.class, () -> clock.sample(0));
  }
}
