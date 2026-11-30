package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.WorkflowCloseFault;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "design.inherent.reform.minecraft.client.ClientEditingWorkflow", remap = false)
abstract class WorkflowCloseFaultMixin {
  @Inject(method = "retire", at = @At("RETURN"))
  private void lootrStyled$afterRetirement(CallbackInfo callback) {
    WorkflowCloseFault.afterRetirement(this);
  }
}
