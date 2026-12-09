package design.inherent.lootr_styled.resources;

import design.inherent.lootr_styled.profile.ClientSettings;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The applied generation's complete supported preview subjects, captured during its reload. Later
 * draft/profile edits cannot change these bytes. It owns no file, renderer, or game-world handle.
 */
public final class AppliedAppearance {
  private final ClientSettings settings;
  private final List<ChestPreviewInputs> chests;
  private final List<BarrelPreviewInputs> barrels;
  private final long bytes;

  private AppliedAppearance(
      ClientSettings settings,
      List<ChestPreviewInputs> chests,
      List<BarrelPreviewInputs> barrels,
      long bytes) {
    this.settings = settings;
    this.chests = List.copyOf(chests);
    this.barrels = List.copyOf(barrels);
    this.bytes = bytes;
  }

  public static AppliedAppearance capture(
      ContainerTargets targets,
      ClientSettings settings,
      PresentationCompiler.Result compiled,
      ResourceAccess lower,
      Consumer<byte[]> nativeModelValidator,
      EmfSupport emf,
      Runnable checkpoint)
      throws IOException {
    var chests = new ArrayList<ChestPreviewInputs>();
    var barrels = new ArrayList<BarrelPreviewInputs>();
    long bytes = 0;
    int files = 0;
    for (boolean first : new boolean[] {false, true}) {
      for (boolean second : new boolean[] {false, true}) {
        checkpoint.run();
        var chest =
            ChestPreviewInputs.captureCompiled(
                targets,
                new ChestPreviewInputs.Subject(settings, first, second, 0),
                compiled,
                lower,
                emf,
                checkpoint);
        chests.add(chest);
        bytes = Math.addExact(bytes, chest.resources().byteSize());
        files = Math.addExact(files, chest.resources().ids().size());
        var barrel =
            BarrelPreviewInputs.captureCompiled(
                targets,
                new BarrelPreviewInputs.Subject(settings, first, second),
                compiled,
                lower,
                nativeModelValidator,
                checkpoint);
        barrels.add(barrel);
        bytes = Math.addExact(bytes, barrel.resources().byteSize());
        files = Math.addExact(files, barrel.resources().ids().size());
        // Count retained copies conservatively; do not assume allocator-level deduplication.
        if (bytes > FrozenResources.DEFAULT_LIMITS.maxBytes()
            || files > FrozenResources.DEFAULT_LIMITS.maxFiles())
          throw new IllegalArgumentException(
              "The applied preview snapshot exceeds its shared input allowance");
      }
    }
    return new AppliedAppearance(settings, chests, barrels, bytes);
  }

  public ClientSettings settings() {
    return settings;
  }

  public long bytes() {
    return bytes;
  }

  public ChestPreviewInputs chest(boolean trapped, boolean looted, float lid) {
    return chests.get((trapped ? 2 : 0) + (looted ? 1 : 0)).withLid(lid);
  }

  public BarrelPreviewInputs barrel(boolean looted, boolean open) {
    return barrels.get((looted ? 2 : 0) + (open ? 1 : 0));
  }

  /** A positive byte-level reuse proof, independent of requested profile names and diagnostics. */
  public boolean matches(ChestPreviewInputs selected, Runnable checkpoint) {
    var subject = selected.subject();
    var current = chest(subject.trapped(), subject.looted(), subject.lid());
    return current.chest().equals(selected.chest())
        && current.texture().equals(selected.texture())
        && current.rig().equals(selected.rig())
        && current.resources().sameContents(selected.resources(), checkpoint);
  }

  public boolean matches(BarrelPreviewInputs selected, Runnable checkpoint) {
    var subject = selected.subject();
    var current = barrel(subject.looted(), subject.open());
    return current.barrel().equals(selected.barrel())
        && current.imageSizes().equals(selected.imageSizes())
        && current.resources().sameContents(selected.resources(), checkpoint);
  }
}
