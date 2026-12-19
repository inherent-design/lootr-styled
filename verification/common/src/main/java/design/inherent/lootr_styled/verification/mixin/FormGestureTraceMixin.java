package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.ScalarGestureTrace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "design.inherent.reform.minecraft.client.SettingsView", remap = false)
abstract class FormGestureTraceMixin {
  @Inject(method = "rebuildWidgets", at = @At("HEAD"))
  private void lootrStyled$before(CallbackInfo callback) {
    ScalarGestureTrace.rebuild("form-rebuild-head", this);
  }

  @Inject(method = "rebuildWidgets", at = @At("RETURN"))
  private void lootrStyled$after(CallbackInfo callback) {
    ScalarGestureTrace.rebuild("form-rebuild-return", this);
  }
}
