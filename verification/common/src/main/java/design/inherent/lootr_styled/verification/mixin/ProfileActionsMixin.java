package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.ProfileSearchAudit;
import design.inherent.reform.operation.OperationDescriptor;
import design.inherent.reform.operation.OperationHandle;
import design.inherent.reform.reference.ReferenceActions;
import design.inherent.reform.reference.ReferenceQuery;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ReferenceActions.class, remap = false)
abstract class ProfileActionsMixin {
  @Inject(method = "search", at = @At("HEAD"))
  private void lootrStyled$submitted(
      OperationDescriptor.EntryPoint entry,
      ReferenceQuery query,
      CallbackInfoReturnable<OperationHandle<?>> out) {
    ProfileSearchAudit.submitted(this, query);
  }
}
