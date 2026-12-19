package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.edit.DraftLimits;
import design.inherent.reform.edit.DraftTree;
import design.inherent.reform.minecraft.client.ClientForm;
import design.inherent.reform.minecraft.client.ClientWorkflowLayout;
import design.inherent.reform.minecraft.client.HeaderComposition;
import design.inherent.reform.minecraft.client.ui.SubjectForms;
import design.inherent.reform.minecraft.client.ui.TextInputParts;
import design.inherent.reform.minecraft.client.ui.ViewSpec;
import design.inherent.reform.owner.OwnerContext;
import design.inherent.reform.presentation.DestinationId;
import design.inherent.reform.presentation.FormComposition;
import design.inherent.reform.presentation.FormModel;
import design.inherent.reform.presentation.FormSelection;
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
    var layout =
        StyleWorkflow.layout(
            form.route(),
            inactiveAction("save_reload"),
            action -> inactiveAction(action.name().toLowerCase(java.util.Locale.ROOT)));
    assertTrue(presentation.validate(List.of(form), layout).valid());
    assertEquals(
        List.of(
            new DestinationId(StyleWorkspace.SETTINGS),
            new DestinationId(StyleWorkspace.FRESH_ANIMATIONS),
            new DestinationId(StyleWorkspace.PROFILES)),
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
    var settings = layout.groups().getFirst();
    assertEquals(1, settings.placements().size());
    assertEquals(form.route(), settings.placements().getFirst().route());
    assertEquals(StyleWorkspace.APPEARANCE, settings.placements().getFirst().id());
    assertEquals("Appearance", settings.path().getFirst().title().getString());
    assertEquals(
        List.of("Appearance", "Fresh Objects", "Profiles"),
        layout.groups().stream()
            .map(group -> group.path().getFirst().title().getString())
            .toList());
    assertTrue(
        layout.groups().stream()
            .allMatch(group -> group.navigation() == ClientWorkflowLayout.GroupNavigation.PAGE));
    var nativeSelection =
        assertInstanceOf(FormSelection.Fields.class, settings.placements().getFirst().selection());
    var nativePaths =
        java.util.Set.of(
            FieldPath.ROOT.field("enabled"),
            FieldPath.ROOT.field("models"),
            FieldPath.ROOT.field("artwork"),
            FieldPath.ROOT.field("potTextures"));
    assertEquals(nativePaths, java.util.Set.copyOf(nativeSelection.paths()));
    var integration = layout.groups().get(1);
    assertEquals(
        List.of(StyleWorkspace.FRESH_ANIMATIONS),
        integration.path().stream().map(ClientWorkflowLayout.Category::id).toList());
    assertEquals(1, integration.placements().size());
    assertEquals(form.route(), integration.placements().getFirst().route());
    assertEquals(StyleWorkspace.FRESH_OBJECTS, integration.placements().getFirst().id());
    var freshSelection =
        assertInstanceOf(
            FormSelection.Subtree.class, integration.placements().getFirst().selection());
    assertEquals(FieldPath.ROOT.field("freshObjects"), freshSelection.path());
    assertTrue(integration.actions().isEmpty());
    assertEquals(
        1, layout.groups().getLast().path().size(), "Profiles keeps its own creator actions");
    var formPresentation = StylePreferences.presentation();
    var model =
        new FormModel(
            StyleSettingsStore.DEFINITION.type(),
            DraftTree.from(
                StyleSettingsStore.DEFINITION.type(),
                ClientSettings.DEFAULTS,
                DraftLimits.CONFIGURATION));
    var projected = nativeSelection.project(model, formPresentation);
    var fields = FormComposition.fields(projected);
    assertEquals(
        nativePaths,
        fields.stream().map(FormModel.Node::path).collect(java.util.stream.Collectors.toSet()));
    var previewSection =
        projected.stream()
            .filter(FormComposition.Box.class::isInstance)
            .map(FormComposition.Box.class::cast)
            .filter(box -> box.id().equals("group:selection"))
            .findFirst()
            .orElseThrow();
    assertEquals(
        java.util.Set.of(StyleProfileViews.MODELS.field(), StyleProfileViews.ARTWORK.field()),
        FormComposition.fields(previewSection.children()).stream()
            .map(FormModel.Node::path)
            .collect(java.util.stream.Collectors.toSet()));
    assertEquals(
        java.util.List.of(freshSelection.path()),
        FormComposition.fields(freshSelection.project(model, formPresentation)).stream()
            .map(FormModel.Node::path)
            .toList());
    for (var field : fields)
      assertSame(
          model.root().children().stream()
              .filter(node -> node.path().equals(field.path()))
              .findFirst()
              .orElseThrow(),
          field,
          "Projection must reuse the original form input");
    assertEquals(
        List.of("save_reload", "reload", "retry", "details"),
        settings.actions().stream().map(action -> action.id().path()).toList());
    assertEquals(
        List.of("export_artwork", "export_model", "folder"),
        layout.groups().getLast().actions().stream().map(action -> action.id().path()).toList());
    assertEquals(
        7,
        layout.groups().stream()
            .flatMap(group -> group.actions().stream())
            .map(ClientWorkflowLayout.Action::id)
            .distinct()
            .count());
  }

  private static ClientWorkflowLayout.Action<Void> inactiveAction(String id) {
    return new ClientWorkflowLayout.Action<>(
        DocumentId.parse("lootr_styled:" + id),
        Component.literal(id),
        Component.empty(),
        Optional::empty,
        () -> {
          throw new AssertionError("Layout construction submitted an operation");
        },
        () -> true,
        ignored -> {
          throw new AssertionError("Layout construction inspected an operation");
        });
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
