package design.inherent.lootr_styled.client;

import design.inherent.lootr_styled.resources.ChestPreviewInputs;
import design.inherent.lootr_styled.resources.PreviewPlayback;
import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.graphics.GraphicGeometryCapacity;
import design.inherent.reform.presentation.graphics.GraphicLedger;
import design.inherent.reform.presentation.graphics.GraphicMesh;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Detached CPU pose owner. It borrows the original aggregate ledger, never a completed operation,
 * worker, renderer, world, or texture decoder. Callers sample explicitly outside drawing.
 */
final class StyleChestPlayback implements AutoCloseable {
  final class Sample implements AutoCloseable {
    private GraphicMesh mesh;
    private GraphicLedger.Allocation allocation;

    private Sample(GraphicMesh mesh, GraphicLedger.Allocation allocation) {
      this.mesh = mesh;
      this.allocation = allocation;
    }

    GraphicMesh mesh() {
      if (mesh == null) throw new IllegalStateException("This CPU pose has retired");
      return mesh;
    }

    /** The receiving frame queue must admit its own payload before this caller drops its copy. */
    @Override
    public void close() {
      synchronized (StyleChestPlayback.this) {
        if (allocation == null) return;
        mesh = null;
        allocation.close();
        allocation = null;
      }
    }
  }

  private final GraphicLedger ledger;
  private final AtomicBoolean retired = new AtomicBoolean();
  private GraphicLedger.Allocation allocation;
  private NativeChestMotion motion;
  private GraphicGeometryCapacity capacity;

  private StyleChestPlayback(GraphicLedger ledger) {
    this.ledger = Objects.requireNonNull(ledger);
  }

  static StyleChestPlayback prepare(
      ChestPreviewInputs input, GraphicLedger ledger, Runnable preparationCheckpoint) {
    Objects.requireNonNull(input);
    Objects.requireNonNull(preparationCheckpoint).run();
    var owner = new StyleChestPlayback(ledger);
    long inputBytes = input.resources().byteSize();
    if (inputBytes > ledger.limits().inputBytes())
      throw new PolicyRefusal("preview.budget", "The chest inputs exceed their captured allowance");
    // Admit the frozen source payload before constructing its detached native/compiled form.
    // The retained charge covers that canonical input plus the full cuboid geometry capacity;
    // it is not a Java heap estimate or a new per-frame allowance.
    owner.allocation = ledger.reserve(inputBytes, 1);
    try {
      owner.motion = new NativeChestMotion(input, ledger.limits(), owner::checkpoint);
      owner.capacity = owner.motion.capacity();
      ledger.grow(
          owner.allocation,
          Math.addExact(
              inputBytes,
              Math.addExact(owner.capacity.geometryBytes(), owner.motion.poseStateBytes())));
      preparationCheckpoint.run();
      return owner;
    } catch (RuntimeException | Error failed) {
      owner.close();
      throw failed;
    }
  }

  GraphicGeometryCapacity capacity() {
    checkpoint();
    return capacity;
  }

  synchronized Sample template() {
    checkpoint();
    var sampleAllocation = ledger.reserve(capacity.geometryBytes(), 1);
    try {
      var mesh = motion.template();
      capacity.require(mesh);
      checkpoint();
      return new Sample(mesh, sampleAllocation);
    } catch (RuntimeException | Error failed) {
      sampleAllocation.close();
      close();
      throw failed;
    }
  }

  synchronized Sample phase(PreviewPlayback.Sample phase) {
    checkpoint();
    var sampleAllocation = ledger.reserve(capacity.geometryBytes(), 1);
    try {
      var mesh = motion.phase(phase).mesh();
      capacity.require(mesh);
      checkpoint();
      return new Sample(mesh, sampleAllocation);
    } catch (RuntimeException | Error failed) {
      sampleAllocation.close();
      close();
      throw failed;
    }
  }

  /**
   * Reserve the complete possible pose before capture, including currently hidden cuboids. Each
   * returned sample retains its own charge until its actual caller-side retirement.
   */
  synchronized Sample sample(float lid, double sampleSeconds) {
    checkpoint();
    if (!Float.isFinite(lid)
        || lid < 0
        || lid > 1
        || !Double.isFinite(sampleSeconds)
        || sampleSeconds < 0
        || sampleSeconds > 1)
      throw new IllegalArgumentException("Chest pose or sample duration is outside its domain");
    var sampleAllocation = ledger.reserve(capacity.geometryBytes(), 1);
    try {
      var mesh = motion.sample(lid, sampleSeconds).mesh();
      capacity.require(mesh);
      checkpoint();
      return new Sample(mesh, sampleAllocation);
    } catch (RuntimeException | Error failed) {
      sampleAllocation.close();
      // A failed expression or canceled traversal may have partially changed the owned pose.
      // It cannot be sampled again as though it were an untouched session.
      close();
      throw failed;
    }
  }

  private void checkpoint() {
    if (retired.get()) throw new CancellationException("This chest playback owner has retired");
  }

  @Override
  public void close() {
    // An ongoing sample sees cancellation before close waits for its CPU traversal to retire.
    retired.set(true);
    synchronized (this) {
      if (motion != null) {
        motion.close();
        motion = null;
      }
      if (allocation != null) {
        allocation.close();
        allocation = null;
      }
    }
  }
}
