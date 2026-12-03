package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.ScrollInputAudit;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe the original method's returned result without replacing or replaying input. */
@Mixin(targets = "design.inherent.reform.minecraft.client.NativeViewport", remap = false)
abstract class ScrollInputMixin {
  @Inject(method = "dragFocused", at = @At("RETURN"))
  private void lootrStyled$childDrag(
      double x,
      double y,
      int button,
      double dx,
      double dy,
      CallbackInfoReturnable<Boolean> callback) {
    ScrollInputAudit.observed((ContainerEventHandler) (Object) this, callback.getReturnValue());
  }
}
