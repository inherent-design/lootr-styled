package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.ProfileSearchAudit;
import design.inherent.reform.reference.ReferenceIndex;
import design.inherent.reform.reference.ReferencePage;
import design.inherent.reform.reference.ReferenceQuery;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe the original immutable profile index; never changes input or results. */
@Mixin(value = ReferenceIndex.class, remap = false)
abstract class ProfileSearchMixin {
  @Inject(method = "search", at = @At("HEAD"))
  private void lootrStyled$start(
      ReferenceQuery query, CallbackInfoReturnable<ReferencePage<?>> out) {
    ProfileSearchAudit.backend(
        "backendStart", ((ReferenceIndex<?, ?>) (Object) this).stamp(), query, null);
  }

  @Inject(method = "search", at = @At("RETURN"))
  private void lootrStyled$returned(
      ReferenceQuery query, CallbackInfoReturnable<ReferencePage<?>> out) {
    ProfileSearchAudit.backend(
        "backendReturn",
        ((ReferenceIndex<?, ?>) (Object) this).stamp(),
        query,
        out.getReturnValue());
  }
}
