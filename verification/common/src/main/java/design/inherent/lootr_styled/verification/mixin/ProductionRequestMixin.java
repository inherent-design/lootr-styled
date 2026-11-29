package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.ProductionPreparationAudit;
import design.inherent.reform.minecraft.client.ClientGraphicHost;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe the actual task's public request; never opens a view or starts work. */
@Mixin(value = ClientGraphicHost.View.class, remap = false)
abstract class ProductionRequestMixin {
  @Inject(method = "zoom", at = @At("HEAD"))
  private void lootrStyled$zoomBefore(
      double factor, org.spongepowered.asm.mixin.injection.callback.CallbackInfo info) {
    design.inherent.lootr_styled.verification.SemanticCameraAudit.method(
        "zoom", "HEAD", (ClientGraphicHost.View<?, ?>) (Object) this);
  }

  @Inject(method = "zoom", at = @At("RETURN"))
  private void lootrStyled$zoomAfter(
      double factor, org.spongepowered.asm.mixin.injection.callback.CallbackInfo info) {
    design.inherent.lootr_styled.verification.SemanticCameraAudit.method(
        "zoom", "RETURN", (ClientGraphicHost.View<?, ?>) (Object) this);
  }

  @Inject(method = "resetCamera", at = @At("HEAD"))
  private void lootrStyled$resetBefore(
      org.spongepowered.asm.mixin.injection.callback.CallbackInfo info) {
    design.inherent.lootr_styled.verification.SemanticCameraAudit.before(
        (ClientGraphicHost.View<?, ?>) (Object) this);
  }

  @Inject(method = "resetCamera", at = @At("RETURN"))
  private void lootrStyled$resetAfter(
      org.spongepowered.asm.mixin.injection.callback.CallbackInfo info) {
    design.inherent.lootr_styled.verification.SemanticCameraAudit.after(
        (ClientGraphicHost.View<?, ?>) (Object) this);
  }

  @Inject(
      method =
          "request(Ljava/lang/Object;)Ldesign/inherent/reform/minecraft/client/ClientGraphicHost$Attempt;",
      at = @At("RETURN"))
  private void lootrStyled$request(
      Object subject, CallbackInfoReturnable<ClientGraphicHost.Attempt> result) {
    ProductionPreparationAudit.requested(
        (ClientGraphicHost.View<?, ?>) (Object) this, result.getReturnValue());
  }

  @Inject(
      method =
          "request(Ljava/lang/Object;Ldesign/inherent/reform/reference/ReferenceAudition;)Ldesign/inherent/reform/minecraft/client/ClientGraphicHost$Attempt;",
      at = @At("RETURN"))
  private void lootrStyled$auditionRequest(
      Object subject,
      design.inherent.reform.reference.ReferenceAudition<?> audition,
      CallbackInfoReturnable<ClientGraphicHost.Attempt> result) {
    ProductionPreparationAudit.requested(
        (ClientGraphicHost.View<?, ?>) (Object) this, result.getReturnValue());
  }
}
