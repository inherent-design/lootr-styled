package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.SearchPaintAudit;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GuiGraphics.class)
abstract class SearchTextPaintMixin {
  @Inject(
      method =
          "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I",
      at = @At("RETURN"))
  private void lootrStyled$searchTextReturned(
      Font font,
      Component text,
      int x,
      int y,
      int color,
      boolean shadow,
      CallbackInfoReturnable<Integer> callback) {
    SearchPaintAudit.textReturned(
        text,
        x,
        y,
        color,
        shadow,
        ((GuiGraphics) (Object) this).containsPointInScissor(x, y),
        callback.getReturnValue());
  }
}
