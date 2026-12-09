package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.CompositionProbeAccess;
import design.inherent.reform.minecraft.client.PreviewController;
import design.inherent.reform.owner.PolicyRefusal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Excluded passive events: raw fields only; no validation reads, requests, or changed return. */
@Mixin(value = PreviewController.class, remap = false)
public abstract class PreviewEntryDemandProbeMixin {
  @Inject(method = "refuse", at = @At("TAIL"))
  private void lootrStyled$refused(PolicyRefusal refused, CallbackInfoReturnable<?> callback) {
    CompositionProbeAccess.noteEntryEvent(this, "refused", refused);
  }

  @Inject(method = "request", at = @At("TAIL"))
  private void lootrStyled$requested(CallbackInfo callback) {
    CompositionProbeAccess.noteEntryEvent(this, "request-returned", null);
  }
}
