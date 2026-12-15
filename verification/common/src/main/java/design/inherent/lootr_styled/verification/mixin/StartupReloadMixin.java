package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.StartupReloadAudit;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ReloadableResourceManager.class)
abstract class StartupReloadMixin {
  @Shadow @Final private PackType type;

  @Inject(method = "createReload", at = @At("HEAD"))
  private void lootrStyled$count(CallbackInfoReturnable<ReloadInstance> callback) {
    if (type == PackType.CLIENT_RESOURCES) StartupReloadAudit.started();
  }
}
