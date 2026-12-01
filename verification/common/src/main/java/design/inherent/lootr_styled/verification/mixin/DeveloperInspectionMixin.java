package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.DeveloperInspectionAudit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Passive witness of the original opt-in product target. */
@Mixin(targets = "design.inherent.lootr_styled.client.StyleDeveloperInspection", remap = false)
abstract class DeveloperInspectionMixin {
  @Inject(method = "capture", at = @At("HEAD"))
  private static void lootrStyled$capture(CallbackInfoReturnable<?> callback) {
    DeveloperInspectionAudit.invoked();
  }
}
