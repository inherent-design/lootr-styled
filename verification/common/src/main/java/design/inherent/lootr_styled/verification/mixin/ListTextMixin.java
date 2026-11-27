package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.ListPaintAudit;
import design.inherent.reform.minecraft.client.ClientTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Records original draw arguments without re-evaluating an authored theme or inspecting cells. */
@Mixin(value = ClientTheme.class, remap = false)
abstract class ListTextMixin {
  @Inject(method = "draw", at = @At("HEAD"))
  private void lootrStyled$listText(
      @Coerce Object canvas,
      Font font,
      ClientTheme.TextRole role,
      Component text,
      int x,
      int y,
      boolean shadow,
      CallbackInfo callback) {
    ListPaintAudit.text(text, x, y);
  }
}
