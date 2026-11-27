package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.ListPaintAudit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "design.inherent.reform.minecraft.client.ChoiceListWidget", remap = false)
abstract class ListPaintMixin {
  @Inject(method = "listClick", at = @At("HEAD"))
  private void lootrStyled$listClickEnter(CallbackInfoReturnable<Boolean> callback) {
    ListPaintAudit.click(this, false, false);
  }

  @Inject(method = "listClick", at = @At("RETURN"))
  private void lootrStyled$listClickReturn(CallbackInfoReturnable<Boolean> callback) {
    ListPaintAudit.click(this, true, callback.getReturnValue());
  }

  @Inject(method = "drawList", at = @At("HEAD"))
  private void lootrStyled$listBegin(CallbackInfo callback) {
    ListPaintAudit.begin(this);
  }

  @Inject(method = "drawList", at = @At("RETURN"))
  private void lootrStyled$listEnd(CallbackInfo callback) {
    ListPaintAudit.end(this);
  }
}
