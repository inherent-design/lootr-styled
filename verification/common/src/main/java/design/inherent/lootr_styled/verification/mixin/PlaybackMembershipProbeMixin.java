package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.CompositionProbeAccess;
import design.inherent.reform.minecraft.client.PreviewFrameBatch;
import java.nio.file.Files;
import java.util.Map;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Excluded observation of a real return value; never changes admission or playback. */
@Mixin(targets = "design.inherent.lootr_styled.client.StylePreviewPlayback", remap = false)
public abstract class PlaybackMembershipProbeMixin {
  @Inject(method = "canResampleMembership", at = @At("RETURN"))
  private static void lootrStyled$membership(
      PreviewFrameBatch.Outcome outcome,
      Map<String, ?> sampled,
      Map<String, ?> current,
      Map<String, ?> previousRefusal,
      CallbackInfoReturnable<Boolean> callback) {
    if (Files.exists(
        Minecraft.getInstance().gameDirectory.toPath().resolve(".lootr-styled-composed-branches")))
      CompositionProbeAccess.noteResample(
          outcome, sampled, current, previousRefusal, callback.getReturnValue());
  }
}
