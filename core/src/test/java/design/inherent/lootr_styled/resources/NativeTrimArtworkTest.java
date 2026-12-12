package design.inherent.lootr_styled.resources;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.ResourceId;
import org.junit.jupiter.api.Test;

class NativeTrimArtworkTest {
  @Test
  void unknownImagesAndTargetsCannotReceiveGuessedTrimMasks() throws Exception {
    for (var layout : ContainerTargets.values())
      for (var id : NativeTrimArtwork.targets(layout))
        assertTrue(
            NativeTrimArtwork.compile(id, ContainerArtworkTest.png(), new TextureImages())
                .isEmpty());
    assertThrows(
        IllegalArgumentException.class,
        () ->
            NativeTrimArtwork.compile(
                ResourceId.parse("minecraft:textures/block/sand.png"),
                new byte[0],
                new TextureImages()));
  }
}
