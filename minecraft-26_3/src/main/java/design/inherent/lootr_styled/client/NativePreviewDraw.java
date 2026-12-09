package design.inherent.lootr_styled.client;

import design.inherent.reform.minecraft.client.NativeGraphicDrawContext;
import net.minecraft.client.gui.components.AbstractWidget;

/** Version-specific public widget submission; the graphics host owns native state and lifetimes. */
final class NativePreviewDraw {
  private NativePreviewDraw() {}

  static void widget(AbstractWidget widget, NativeGraphicDrawContext context) {
    widget.extractRenderState(context.graphics(), 0, 0, 0);
  }
}
