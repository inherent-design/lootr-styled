package design.inherent.lootr_styled.verification.mixin;

import design.inherent.lootr_styled.verification.CompositionProbeAccess;
import design.inherent.reform.minecraft.client.ClientEditor;
import design.inherent.reform.minecraft.client.ClientGraphicHost;
import design.inherent.reform.presentation.ui.UiScope;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Excluded observation only; inactive outside the explicitly prepared branch fixture. */
@Mixin(targets = "design.inherent.lootr_styled.client.StyleProfileViews", remap = false)
public abstract class CompositionProbeMixin {
  @Inject(method = "preview", at = @At("RETURN"))
  private static void lootrStyled$observe(
      UiScope scope,
      ClientEditor<?> editor,
      ClientGraphicHost host,
      String title,
      CallbackInfoReturnable<?> callback) {
    var directory = Minecraft.getInstance().gameDirectory.toPath();
    boolean comparison =
        title.equals("Appearance preview")
            && Files.exists(directory.resolve(".lootr-styled-composed-branches"));
    boolean creator =
        (title.equals("Profile preview") || title.equals("Appearance preview"))
            && Files.exists(directory.resolve(".lootr-styled-creator-journey"));
    if (comparison || creator) CompositionProbeAccess.capture(callback.getReturnValue(), host);
  }
}
