package design.inherent.lootr_styled.verification.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import design.inherent.lootr_styled.verification.SearchPaintAudit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes submitted native positions only while the watched search text is drawing. */
@Mixin(BufferBuilder.class)
abstract class SearchVertexMixin {
  @Inject(method = "addVertex(FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;", at = @At("RETURN"))
  private void lootrStyled$searchVertexReturned(
      float x, float y, float z, CallbackInfoReturnable<VertexConsumer> callback) {
    SearchPaintAudit.vertex(x, y, z);
  }
}
