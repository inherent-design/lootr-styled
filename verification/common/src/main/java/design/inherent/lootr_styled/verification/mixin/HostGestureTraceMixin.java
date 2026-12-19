package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.ScalarGestureTrace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "design.inherent.reform.minecraft.client.FormHostScreen", remap = false)
abstract class HostGestureTraceMixin {
  @Inject(method = "requestRebuild", at = @At("HEAD"))
  private void lootrStyled$before(CallbackInfo callback) {
    ScalarGestureTrace.rebuild("host-rebuild-head", this);
  }

  @Inject(method = "requestRebuild", at = @At("RETURN"))
  private void lootrStyled$after(CallbackInfo callback) {
    ScalarGestureTrace.rebuild("host-rebuild-return", this);
  }
}
