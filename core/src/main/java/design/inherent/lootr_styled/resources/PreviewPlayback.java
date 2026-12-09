package design.inherent.lootr_styled.resources;

/** One ephemeral owner-controlled clock shared by both sides of a preview comparison. */
public final class PreviewPlayback {
  public static final int SAMPLES = 80;
  public static final double SAMPLES_PER_SECOND = 20;
  private static final long CYCLE_NANOS = 4_000_000_000L;
  private long startedAt, heldNanos;
  private boolean playing, retired;

  public record Sample(int frame, int nextFrame, float blend, float lid, boolean playing) {
    public Sample(int frame, float lid, boolean playing) {
      this(frame, (frame + 1) % SAMPLES, 0, lid, playing);
    }
  }

  public void play(long now) {
    requireOpen();
    if (playing) return;
    startedAt = now;
    playing = true;
  }

  public void pause(long now) {
    requireOpen();
    heldNanos = phase(now);
    playing = false;
  }

  /** Scrubbing uses the opening segment and always pauses at the explicit physical pose. */
  public void lid(float progress) {
    requireOpen();
    if (!Float.isFinite(progress) || progress < 0 || progress > 1)
      throw new IllegalArgumentException("Lid position must be between zero and one");
    heldNanos = Math.round(progress * 500_000_000L);
    playing = false;
  }

  /** Reading a sample does not advance state. Rendering frequency is not animation time. */
  public Sample sample(long now) {
    requireOpen();
    long phase = phase(now), sampleNanos = CYCLE_NANOS / SAMPLES;
    int frame = (int) (phase / sampleNanos), nextFrame = (frame + 1) % SAMPLES;
    float blend = (float) ((double) (phase % sampleNanos) / sampleNanos);
    float lid = Math.fma(lidAt(nextFrame) - lidAt(frame), blend, lidAt(frame));
    return new Sample(frame, nextFrame, blend, lid, playing);
  }

  public static float lidAt(int frame) {
    if (frame < 0 || frame >= SAMPLES)
      throw new IllegalArgumentException("Animation sample is outside the clip");
    if (frame < 10) return frame / 10f;
    if (frame < 40) return 1;
    if (frame < 50) return 1 - (frame - 40) / 10f;
    return 0;
  }

  public void retire() {
    retired = true;
    playing = false;
  }

  private long phase(long now) {
    return (heldNanos + (playing ? Math.max(0, now - startedAt) % CYCLE_NANOS : 0)) % CYCLE_NANOS;
  }

  private void requireOpen() {
    if (retired) throw new IllegalStateException("Preview playback is retired");
  }
}
