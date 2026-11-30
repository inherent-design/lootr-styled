package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.SearchPaintAudit;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GuiGraphics.class)
abstract class SearchTextPaintMixin {
  @Inject(
      method =
          "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I",
      at = @At("HEAD"))
  private void lootrStyled$searchTextBegin(
      Font font,
      Component text,
      int x,
      int y,
      int color,
      boolean shadow,
      CallbackInfoReturnable<Integer> callback) {
    if (SearchPaintAudit.isPainting())
      SearchPaintAudit.beginText(((GuiGraphics) (Object) this)::containsPointInScissor);
  }

  @Inject(method = "flush", at = @At("RETURN"))
  private void lootrStyled$searchFlushReturned(
      org.spongepowered.asm.mixin.injection.callback.CallbackInfo callback) {
    SearchPaintAudit.flushReturned();
  }

  @Inject(method = "flush", at = @At("HEAD"))
  private void lootrStyled$searchFlushEntering(
      org.spongepowered.asm.mixin.injection.callback.CallbackInfo callback) {
    if (!SearchPaintAudit.isDrawingText()) return;
    int[] box = new int[4], viewport = new int[4];
    GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, box);
    GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
    SearchPaintAudit.flushEntering(GL11.glIsEnabled(GL11.GL_SCISSOR_TEST), box, viewport);
  }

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
