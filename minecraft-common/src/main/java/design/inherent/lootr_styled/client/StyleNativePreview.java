package design.inherent.lootr_styled.client;

import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.minecraft.client.*;
import design.inherent.reform.owner.PolicyRefusal;
import design.inherent.reform.presentation.graphics.GraphicCamera;
import design.inherent.reform.value.ValueType;
import design.inherent.reform.value.ValueTypes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;

/** Two synchronized domain subjects submitted by the existing shared mesh renderer and host. */
final class StyleNativePreview implements NativeGraphicAdapter<String> {
  static final StyleNativePreview INSTANCE = new StyleNativePreview();
  private static final ValueType<String> TYPE = ValueTypes.text(StyleSceneClip.MAX_TEXT);

  private StyleNativePreview() {}

  public DocumentId id() {
    return DocumentId.parse("lootr_styled:comparison");
  }

  public ValueType<String> inputType() {
    return TYPE;
  }

  public Prepared prepare(String input, NativeGraphicPreparationContext context) {
    var clip = StyleSceneClip.decode(input);
    var prepared = new Comparison(context);
    context.own(prepared);
    for (var pane : clip.panes()) {
      if (pane.frames().size() != 1)
        throw new PolicyRefusal(
            "lootr_styled.preview.animation_unavailable", "Animated frame submission is not ready");
      var graphic =
          ClientMeshGraphic.prepare(
              pane.frames().getFirst(), context.ledger(), 8, context::isCurrent);
      prepared.graphics.add(graphic);
      prepared.widgets.add(
          graphic.widget(
              Component.literal(pane.title()),
              () -> prepared.camera,
              PreviewPresentation.standard()));
      var label = new StringWidget(Component.literal(pane.title()), Minecraft.getInstance().font);
      prepared.labels.add(label);
    }
    return prepared;
  }

  private static final class Comparison implements Prepared {
    private final NativeGraphicPreparationContext owner;
    private final List<ClientMeshGraphic> graphics = new ArrayList<>();
    private final List<AbstractWidget> widgets = new ArrayList<>(), labels = new ArrayList<>();
    private GraphicCamera camera = GraphicCamera.STANDARD;
    private boolean released;

    Comparison(NativeGraphicPreparationContext owner) {
      this.owner = owner;
    }

    public ClientMeshGraphic.DrawOutcome draw(NativeGraphicDrawContext context) {
      if (released || !owner.isCurrent())
        throw new PolicyRefusal("preview.stale", "The comparison is no longer current");
      camera = context.camera();
      int count = widgets.size(), gap = count == 1 ? 0 : 8;
      boolean stack = count == 2 && context.width() < 480;
      int width = stack ? context.width() : (context.width() - gap) / count;
      int height = stack ? (context.height() - gap) / count : context.height();
      int titleHeight = Minecraft.getInstance().font.lineHeight + 4;
      if (width < 140 || height - titleHeight < 64)
        throw new PolicyRefusal(
            "lootr_styled.preview.small_viewport",
            "Enlarge the preview to compare these appearances");
      for (int i = 0; i < count; i++) {
        int x = context.x() + (stack ? 0 : i * (width + gap));
        int y = context.y() + (stack ? i * (height + gap) : 0);
        var label = labels.get(i);
        label.setX(x);
        label.setY(y);
        label.setWidth(width);
        label.setHeight(titleHeight);
        NativePreviewDraw.widget(label, context);
        var widget = widgets.get(i);
        widget.setX(x);
        widget.setY(y + titleHeight);
        widget.setWidth(width);
        widget.setHeight(height - titleHeight);
        NativePreviewDraw.widget(widget, context);
        var failure = graphics.get(i).failure();
        if (failure.isPresent()) {
          if (failure.orElseThrow() instanceof RuntimeException problem) throw problem;
          throw new IllegalStateException("The comparison renderer failed", failure.orElseThrow());
        }
      }
      return ClientMeshGraphic.DrawOutcome.RENDERED;
    }

    public void release(NativeGraphicReleaseContext context) {
      if (released) return;
      RuntimeException failure = null;
      for (var graphic : graphics) {
        try {
          graphic.close();
        } catch (RuntimeException failed) {
          if (failure == null) failure = failed;
          else failure.addSuppressed(failed);
        }
      }
      if (failure != null) throw failure;
      released = true;
      graphics.clear();
      widgets.clear();
      labels.clear();
    }
  }
}
