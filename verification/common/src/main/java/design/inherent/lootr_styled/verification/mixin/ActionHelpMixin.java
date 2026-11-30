package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.ActionHelpAudit;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe the library's actual formatted result without replacing it or invoking a command. */
@Mixin(targets = "design.inherent.reform.minecraft.client.ActionHelp", remap = false)
abstract class ActionHelpMixin {
  @Inject(method = "summarize", at = @At("RETURN"))
  private static void lootrStyled$help(List<?> parts, CallbackInfoReturnable<Component> callback) {
    ActionHelpAudit.observe(callback.getReturnValue());
  }
}
