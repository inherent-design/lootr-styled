package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.minecraft.client.ClientForm;
import design.inherent.reform.minecraft.client.ClientWorkflowLayout;
import design.inherent.reform.minecraft.client.HeaderComposition;
import design.inherent.reform.minecraft.client.ui.SubjectForms;
import design.inherent.reform.minecraft.client.ui.TextInputParts;
import design.inherent.reform.minecraft.client.ui.ViewSpec;
import design.inherent.reform.owner.OwnerContext;
import design.inherent.reform.presentation.DestinationId;
import design.inherent.reform.presentation.ui.UiActionResult;
import design.inherent.reform.presentation.ui.UiLimits;
import design.inherent.reform.presentation.ui.UiScope;
import design.inherent.reform.presentation.ui.UiTextBuffer;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class StyleWorkspaceTest {
  @Test
  void pendingRetryDoesNotKeepTheUnavailableCaptionAndActions() {
    var unavailable =
        StylePreferences.availability(
            design.inherent.reform.minecraft.client.ClientFileSettings.Lifecycle.UNAVAILABLE);
    var loading =
        StylePreferences.availability(
            design.inherent.reform.minecraft.client.ClientFileSettings.Lifecycle.INITIALIZING);
    assertTrue(unavailable.canRetry());
    assertFalse(loading.canRetry());
    assertFalse(loading.ready());
    assertEquals("Loading settings…", loading.message().getString());
    assertNotEquals(unavailable.message(), loading.message());
    assertTrue(
        StylePreferences.availability(
                design.inherent.reform.minecraft.client.ClientFileSettings.Lifecycle.READY)
            .ready());
    assertFalse(
        StylePreferences.availability(
                design.inherent.reform.minecraft.client.ClientFileSettings.Lifecycle.CLOSED)
            .canRetry());
  }

  @Test
  void homeTargetsStableCategoriesWithoutOpeningASettingsOwner() {
    var presentation =
        StyleWorkspace.presentation(
            StyleSettingsStore.DEFINITION.id(),
            () -> {
              throw new AssertionError("Metadata admission opened graphics");
            });
    var form =
        ClientForm.of(
            StyleSettingsStore.DEFINITION.id(),
            Component.literal("Appearance"),
            () -> {
              throw new AssertionError("Metadata admission read availability");
            },
            ignored -> {
              throw new AssertionError("Metadata admission opened the editor");
            },
            Optional.empty());
    var placement =
        new ClientWorkflowLayout.Placement(
            DocumentId.parse("lootr_styled:appearance"),
            form.route(),
            Component.literal("Appearance"),
            Optional.empty());
    var layout =
        new ClientWorkflowLayout(
            List.of(
                new ClientWorkflowLayout.Group(
                    List.of(StyleWorkspace.settings()), List.of(placement), List.of()),
                new ClientWorkflowLayout.Group(
                    List.of(StyleWorkspace.profiles()), List.of(), List.of())),
            List.of());
    assertTrue(presentation.validate(List.of(form), layout).valid());
    assertEquals(
        List.of(
            new DestinationId(StyleWorkspace.SETTINGS), new DestinationId(StyleWorkspace.PROFILES)),
        presentation.home().orElseThrow().featured());
    assertEquals(DestinationId.parse("lootr_styled:home"), presentation.home().orElseThrow().id());
    assertEquals("Lootr: Styled", presentation.identity().title().getString());
    assertEquals("Container appearance", presentation.identity().subtitle().getString());
    assertTrue(presentation.initial().isEmpty());
    assertEquals(
        List.of(HeaderComposition.Slot.IDENTITY, HeaderComposition.Slot.LOCATION),
        presentation.header().rows().getFirst().slots());
    assertTrue(presentation.header().canvas().isEmpty());
    var view = presentation.views().get(new DestinationId(StyleWorkspace.PROFILES));
    assertNotNull(view);
    assertEquals(new DestinationId(StyleWorkspace.PROFILES), view.key().id());
    assertTrue(presentation.referenceTasks().isEmpty());
    assertEquals(FieldPath.ROOT.field("models"), StyleProfileViews.MODELS.field());
    assertEquals(FieldPath.ROOT.field("artwork"), StyleProfileViews.ARTWORK.field());
    var missingProfiles = new ClientWorkflowLayout(List.of(layout.groups().getFirst()), List.of());
    assertFalse(presentation.validate(List.of(form), missingProfiles).valid());
  }

  @Test
  @SuppressWarnings("unchecked") // The authored lid control retains the declared Float value type.
  void previewSubjectControlsKeepAppearanceIndependentOfPhysicalPose() {
    try (var owner =
            new OwnerContext(Runnable::run, Runnable::run, () -> {}, OwnerContext.Limits.STANDARD);
        var scope = UiScope.borrow(owner, UiLimits.STANDARD)) {
      var initial = new StyleGraphicSubject(StyleGraphicSubject.Container.BARREL, false, false, 0);
      var form =
          SubjectForms.of(
              scope,
              DocumentId.parse("test:styled_subject"),
              StyleGraphicSubject.TYPE,
              initial,
              StyleProfileViews::subjectControls);
      var content = (ViewSpec.Column) form.content();
      var choice = (ViewSpec.ChoiceList) content.children().get(0);
      var looted = (ViewSpec.Toggle) content.children().get(1);
      var barrel = (ViewSpec.Show) content.children().get(2);
      var chest = (ViewSpec.Show) content.children().get(3);
      assertEquals(3, choice.parts().visibleRows());
      assertEquals(
          List.of("barrel", "chest", "trapped"),
          choice.parts().data().snapshot().value().items().stream()
              .map(item -> item.key())
              .toList());
      assertTrue(barrel.test().snapshot().value());
      assertFalse(chest.test().snapshot().value());
      var barrelContent = (ViewSpec.Column) barrel.yes().build(scope);
      var open = (ViewSpec.Toggle) barrelContent.children().getFirst();
      assertEquals("Barrel open", open.parts().label().resolve().getString());
      var chestContent = (ViewSpec.Column) chest.yes().build(scope);
      var lidContent = (ViewSpec.Column) chestContent.children().getFirst();
      var slider =
          (ViewSpec.ScalarSlider<Float>)
              lidContent.children().stream()
                  .filter(ViewSpec.ScalarSlider.class::isInstance)
                  .findFirst()
                  .orElseThrow();
      var combinations = new java.util.HashSet<StyleGraphicSubject>();
      try (var attachment = scope.child()) {
        var control = slider.parts().attach(attachment);
        for (var container : choice.parts().data().snapshot().value().items()) {
          var selected = choice.parts().accept().invoke(container.key());
          assertInstanceOf(UiActionResult.Applied.class, selected, selected.toString());
          boolean isBarrel = container.key().equals("barrel");
          assertEquals(isBarrel, barrel.test().snapshot().value());
          assertEquals(!isBarrel, chest.test().snapshot().value());
          for (boolean used : List.of(false, true))
            for (boolean opened : List.of(false, true)) {
              looted.parts().binding().changes().invoke(used);
              if (isBarrel) open.parts().binding().changes().invoke(opened);
              else {
                var capture = control.begin().capture().orElseThrow();
                assertInstanceOf(
                    UiActionResult.Applied.class, control.slide(capture, opened ? 1f : 0f));
                assertInstanceOf(UiActionResult.Applied.class, control.commit(capture));
              }
              var value = form.value().snapshot().value();
              assertEquals(used, value.looted());
              assertEquals(opened, value.opened());
              combinations.add(value);
            }
        }
        assertEquals(12, combinations.size());
        choice.parts().accept().invoke("chest");
        var before = form.value().snapshot().value();
        var capture = control.begin().capture().orElseThrow();
        control.slide(capture, 0.37125f);
        assertEquals(before, form.value().snapshot().value());
        // The declared 0.01 pointer step does not limit the adjacent exact input.
        assertEquals(0.37f, form.displayValue().snapshot().value().lid());
        assertInstanceOf(UiActionResult.Applied.class, control.commit(capture));
        assertEquals(0.37f, form.value().snapshot().value().lid());
        looted.parts().binding().changes().invoke(!before.looted());
        assertEquals(0.37f, form.value().snapshot().value().lid());
        assertEquals(!before.looted(), form.value().snapshot().value().looted());
        var retired = control.begin().capture().orElseThrow();
        control.slide(retired, 0.8f);
        looted.parts().binding().changes().invoke(before.looted());
        assertEquals(0.37f, form.displayValue().snapshot().value().lid());
        assertInstanceOf(UiActionResult.Refused.class, control.commit(retired));
        assertEquals(0.37f, form.value().snapshot().value().lid());
        assertEquals(before.looted(), form.value().snapshot().value().looted());
        var exact =
            (ViewSpec.TextInput<?>)
                lidContent.children().stream()
                    .filter(ViewSpec.TextInput.class::isInstance)
                    .findFirst()
                    .orElseThrow();
        enter(exact.parts(), "0.37125");
        assertInstanceOf(UiActionResult.Applied.class, exact.parts().submit().invoke(null));
        assertEquals(0.37125f, form.value().snapshot().value().lid());
        enter(exact.parts(), "invalid");
        assertInstanceOf(UiActionResult.Refused.class, exact.parts().submit().invoke(null));
        assertEquals(0.37125f, form.value().snapshot().value().lid());
        assertEquals("invalid", exact.parts().value().snapshot().value().buffer().text());
        assertThrows(IllegalArgumentException.class, () -> before.withLid(Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> before.withLid(1.01f));
      }
    }
  }

  private static <S> void enter(TextInputParts<S> parts, String text) {
    var shown = parts.value().snapshot().value();
    assertInstanceOf(
        UiActionResult.Applied.class,
        parts.changes().invoke(new UiTextBuffer.Change<>(shown.stamp(), UiTextBuffer.atEnd(text))));
  }
}
