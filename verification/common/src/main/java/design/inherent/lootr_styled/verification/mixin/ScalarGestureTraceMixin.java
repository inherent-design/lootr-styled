package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.ScalarGestureTrace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "design.inherent.reform.minecraft.client.ScalarSliderWidget", remap = false)
abstract class ScalarGestureTraceMixin {
  @Inject(method = "cancel", at = @At("HEAD"))
  private void lootrStyled$cancel(CallbackInfoReturnable<Boolean> callback) {
    ScalarGestureTrace.cancel(this);
  }
}
