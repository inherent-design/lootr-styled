package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.SearchPaintAudit;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EditBox.class)
abstract class SearchInputPaintMixin {
  @Shadow private Component hint;

  @Inject(method = "renderWidget", at = @At("HEAD"))
  private void lootrStyled$searchPaintBegin(CallbackInfo callback) {
    SearchPaintAudit.begin((EditBox) (Object) this, hint);
  }

  @Inject(method = "renderWidget", at = @At("RETURN"))
  private void lootrStyled$searchPaintEnd(CallbackInfo callback) {
    SearchPaintAudit.end((EditBox) (Object) this);
  }
}
