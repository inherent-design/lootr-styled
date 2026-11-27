package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.ProfileSearchAudit;
import design.inherent.reform.reference.ReferenceActions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "design.inherent.lootr_styled.client.StylePreferences", remap = false)
abstract class ProfileActionsIdentityMixin {
  @Inject(method = "profileReferences", at = @At("RETURN"))
  private static void lootrStyled$actualActions(
      CallbackInfoReturnable<ReferenceActions<?, ?>> out) {
    ProfileSearchAudit.actions(out.getReturnValue());
  }
}
