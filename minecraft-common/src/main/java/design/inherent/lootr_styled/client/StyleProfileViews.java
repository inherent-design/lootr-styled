package design.inherent.lootr_styled.client;

import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.minecraft.client.ClientEditor;
import design.inherent.reform.minecraft.client.ClientGraphicHost;
import design.inherent.reform.minecraft.client.ClientSectionParts;
import design.inherent.reform.minecraft.client.PreviewBranch;
import design.inherent.reform.minecraft.client.PreviewCompositionState;
import design.inherent.reform.minecraft.client.PreviewController;
import design.inherent.reform.minecraft.client.PreviewPresentation;
import design.inherent.reform.minecraft.client.PreviewSource;
import design.inherent.reform.minecraft.client.ui.CompletionParts;
import design.inherent.reform.minecraft.client.ui.ControlChoice;
import design.inherent.reform.minecraft.client.ui.NumberControlMode;
import design.inherent.reform.minecraft.client.ui.ReferencePickerView;
import design.inherent.reform.minecraft.client.ui.SubjectBuilder;
import design.inherent.reform.minecraft.client.ui.SubjectForms;
import design.inherent.reform.minecraft.client.ui.UiText;
import design.inherent.reform.minecraft.client.ui.ViewSpec;
import design.inherent.reform.minecraft.client.ui.Views;
import design.inherent.reform.presentation.UiLayout;
import design.inherent.reform.presentation.ViewStateKey;
import design.inherent.reform.presentation.ui.*;
import design.inherent.reform.value.ValueTypes;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;

/** Domain declarations over shared pickers, canonical fields, and the existing preview lane. */
final class StyleProfileViews {
  static final PickerRole<ClientSettings> MODELS =
      new PickerRole<>("models", FieldPath.ROOT.field("models"));
  static final PickerRole<ClientSettings> ARTWORK =
      new PickerRole<>("artwork", FieldPath.ROOT.field("artwork"));

  private static final StyleGraphicSubject INITIAL_SUBJECT =
      new StyleGraphicSubject(StyleGraphicSubject.Container.BARREL, false, false, 0);
  private static final UiLayout.Offer PREVIEW_HEIGHT = new UiLayout.Offer(195, 223, 324, 1, 1);

  private StyleProfileViews() {}

  static ViewSpec appearance(UiScope scope, ClientSectionParts<ClientSettings> parts) {
    var models = inlinePicker(scope, parts, MODELS);
    var artwork = inlinePicker(scope, parts, ARTWORK);
    var preview =
        preview(
            scope,
            parts.editor().orElseThrow(),
            parts.graphics(StyleWorkspace.PREVIEW_LIMITS, 2),
            "Appearance preview");
    preview.edited().activateAfterSelection(List.of(models, artwork));
    return Views.browser(
        "appearance-profiles",
        12,
        12,
        List.of(
            Views.frame(
                "selection-width",
                new UiLayout.Frame(
                    new UiLayout.Offer(240, 360, UiLayout.LIMIT, 3, 3),
                    0,
                    UiLayout.Alignment.START),
                Views.column(
                    "selectors",
                    List.of(
                        frame("models", inline(scope, parts, models, MODELS, "Models")),
                        frame("artwork", inline(scope, parts, artwork, ARTWORK, "Artwork"))))),
            Views.frame(
                "preview-width",
                new UiLayout.Frame(
                    new UiLayout.Offer(560, 840, UiLayout.LIMIT, 7, 7),
                    0,
                    UiLayout.Alignment.START),
                automatic(preview, PreviewPresentation.PaneLayout.STACKED))));
  }

  static ViewSpec profiles(
      UiScope scope, ClientEditor<ClientSettings> editor, ClientGraphicHost host) {
    var picker =
        ReferencePicker.open(
            scope,
            editor.actions(),
            StyleSettingsStore.PROFILES,
            StylePreferences::profileReferences,
            List.of(MODELS, ARTWORK),
            Map.of(),
            ReferencePicker.Policy.STANDARD,
            System::nanoTime);
    var preview = preview(scope, editor, host, "Profile preview");
    var browser =
        ReferencePickerView.build(
            scope,
            picker,
            new ReferencePickerView.Presentation<>(
                text("Profiles"),
                text(
                    "Preview a profile without changing your settings. Select it for Models or Artwork when you want to use it."),
                text("Available profiles"),
                text("Search profiles"),
                List.of(
                    new ReferencePickerView.RoleAction<>(MODELS, text("Select for Models")),
                    new ReferencePickerView.RoleAction<>(ARTWORK, text("Select for Artwork"))),
                4,
                2),
            Optional.empty());
    var roleActions =
        Views.actions(
            "audition-role",
            List.of(
                Views.action(
                    "models",
                    text("Try for Models"),
                    text("Preview the inspected profile's models without selecting or saving it."),
                    command(
                        preview,
                        () ->
                            preview.edited().follow(picker, MODELS, Component.literal("Models")))),
                Views.action(
                    "artwork",
                    text("Try for Artwork"),
                    text("Preview the inspected profile's artwork without selecting or saving it."),
                    command(
                        preview,
                        () ->
                            preview
                                .edited()
                                .follow(picker, ARTWORK, Component.literal("Artwork")))),
                Views.action(
                    "draft",
                    text("Preview my selections"),
                    text(
                        "Return to the settings being edited without saving or reloading resources."),
                    command(preview, preview.edited()::draft))));
    return Views.column(
        "profiles",
        List.of(
            roleActions,
            Views.browser(
                "browser-preview",
                12,
                12,
                List.of(frame("browser", browser), frame("preview", automatic(preview))))));
  }

  private static ReferencePicker<ClientSettings, String> inlinePicker(
      UiScope scope, ClientSectionParts<ClientSettings> parts, PickerRole<ClientSettings> role) {
    var field = parts.field(role.field(), StyleSettingsStore.PROFILE);
    return ReferencePicker.open(
        scope,
        field.binding(),
        StyleSettingsStore.DEFINITION,
        StyleSettingsStore.PROFILES,
        StylePreferences::profileReferences,
        List.of(role),
        Map.of(role.id(), field.frontend()),
        ReferencePicker.Policy.STANDARD,
        System::nanoTime);
  }

  private static ViewSpec inline(
      UiScope scope,
      ClientSectionParts<ClientSettings> parts,
      ReferencePicker<ClientSettings, String> picker,
      PickerRole<ClientSettings> role,
      String caption) {
    var field = parts.field(role.field(), StyleSettingsStore.PROFILE);
    var expanded =
        scope.local(
            new ViewStateKey<>(
                DocumentId.parse("lootr_styled:manual_" + role.id()), ValueTypes.bool()),
            false);
    var browser =
        ReferencePickerView.build(
            scope,
            picker,
            new ReferencePickerView.Presentation<>(
                text("Choose a profile"),
                text("Choosing a row changes " + caption + " in this draft."),
                text("Available profiles"),
                text("Search profiles"),
                List.of(new ReferencePickerView.RoleAction<>(role, text("Select for " + caption))),
                4,
                2),
            Optional.of(role));
    return Views.column(
        role.id(),
        List.of(
            field.label("label"),
            field.description("description"),
            Views.padding(
                "input-spacing",
                new UiLayout.Insets(0, 0, 6, 0),
                field.controlSurface(
                    "control",
                    browser,
                    UiBindings.local(expanded),
                    text(caption + " ID"),
                    new CompletionParts(
                        picker.suggestions(ReferenceSuggestions.Policy.STANDARD),
                        text("Profile ID suggestions"),
                        4))),
            field.feedback("feedback")));
  }

  static void subjectControls(SubjectBuilder<StyleGraphicSubject> builder) {
    var containers = ValueTypes.enumeration(StyleGraphicSubject.Container.class);
    var container =
        new UiLens<>(StyleGraphicSubject::container, StyleGraphicSubject::withContainer);
    builder
        .choice(
            "container",
            containers,
            container,
            List.of(
                new ControlChoice<>("barrel", text("Barrel"), StyleGraphicSubject.Container.BARREL),
                new ControlChoice<>("chest", text("Chest"), StyleGraphicSubject.Container.CHEST),
                new ControlChoice<>(
                    "trapped", text("Trapped chest"), StyleGraphicSubject.Container.TRAPPED_CHEST)))
        .label(text("Container"))
        .help(
            text(
                "Preview chests and barrels here. Check other container textures in the world. Pose controls keep their values when you switch containers."));
    builder
        .toggle(
            "looted", new UiLens<>(StyleGraphicSubject::looted, StyleGraphicSubject::withLooted))
        .label(text("Looted appearance"))
        .help(
            text("Preview this player or team's looted appearance, not the container's contents."));
    var context = builder.context();
    var barrel =
        context.equalTo(
            "barrel-selected", containers, container, StyleGraphicSubject.Container.BARREL);
    var chest =
        context
            .scope()
            .derive(
                new ViewStateKey<>(
                    DocumentId.parse("lootr_styled:chest_subject"), ValueTypes.bool()),
                List.of(barrel),
                inputs -> !inputs.value(barrel));
    builder.when(
        "barrel-pose",
        barrel,
        controls ->
            controls
                .toggle(
                    "open",
                    new UiLens<>(StyleGraphicSubject::open, StyleGraphicSubject::withBarrelOpen))
                .label(text("Barrel open"))
                .help(
                    text(
                        "Preview the barrel's physical open state, independently of loot appearance.")));
    builder.when(
        "chest-pose",
        chest,
        controls ->
            controls
                .number(
                    "lid",
                    StyleGraphicSubject.LID_TYPE,
                    new UiLens<>(StyleGraphicSubject::lid, StyleGraphicSubject::withLid))
                .label(text("Lid position"))
                .help(
                    text(
                        "0 is closed; 1 is open. Setting a manual pose pauses playback; it does not change the world."))
                .presentation(NumberControlMode.SLIDER_WITH_INPUT));
  }

  private record Preview(
      PreviewController.Composition<StyleGraphicSubject> composition,
      PreviewController<ClientSettings, StyleGraphicSubject> edited,
      StylePreviewPlayback playback) {}

  private static Preview preview(
      UiScope scope, ClientEditor<ClientSettings> editor, ClientGraphicHost host, String title) {
    var subjects =
        SubjectForms.of(
            scope,
            DocumentId.parse("lootr_styled:preview_subject"),
            StyleGraphicSubject.TYPE,
            INITIAL_SUBJECT,
            StyleProfileViews::subjectControls);
    var playback = new StylePreviewPlayback(scope, subjects);
    var edited =
        new java.util.concurrent.atomic.AtomicReference<
            PreviewController<ClientSettings, StyleGraphicSubject>>();
    var composition =
        PreviewController.composition(
            scope,
            host,
            subjects,
            Component.literal(title),
            List.of(
                new PreviewBranch<>(
                    "current",
                    Component.literal("A: Current appearance"),
                    PreviewSource.loaded(
                        new StyleAnimatedProviders.Applied(
                            StyleWorkspace.PREVIEW_LIMITS, playback)),
                    PreviewBranch.Role.BASELINE,
                    PreviewBranch.Entry.WHEN_READY_ONCE),
                new PreviewBranch<>(
                    "selected",
                    Component.literal("B: Selected appearance"),
                    PreviewSource.draft(
                        editor,
                        new StyleAnimatedProviders.Draft(StyleWorkspace.PREVIEW_LIMITS, playback),
                        edited::set),
                    PreviewBranch.Role.CANDIDATE,
                    PreviewBranch.Entry.WHEN_READY_ONCE)));
    composition.equivalence(
        (baseline, candidate) -> {
          if (baseline.stamp().isEmpty()
              || candidate.stamp().isEmpty()
              || !baseline
                  .stamp()
                  .orElseThrow()
                  .resources()
                  .snapshot()
                  .equals(candidate.stamp().orElseThrow().resources().snapshot()))
            return PreviewCompositionState.Equality.UNKNOWN;
          var a =
              baseline.facts().stream()
                  .filter(f -> f.id().equals(StyleSceneComparison.IDENTITY))
                  .findFirst();
          var b =
              candidate.facts().stream()
                  .filter(f -> f.id().equals(StyleSceneComparison.IDENTITY))
                  .findFirst();
          if (a.isEmpty() || b.isEmpty()) return PreviewCompositionState.Equality.UNKNOWN;
          return a.orElseThrow().value().equals(b.orElseThrow().value())
              ? PreviewCompositionState.Equality.EQUAL
              : PreviewCompositionState.Equality.DIFFERENT;
        });
    playback.bind(composition);
    return new Preview(composition, java.util.Objects.requireNonNull(edited.get()), playback);
  }

  private static ViewSpec automatic(Preview preview) {
    return automatic(preview, PreviewPresentation.PaneLayout.AUTOMATIC);
  }

  private static ViewSpec automatic(Preview preview, PreviewPresentation.PaneLayout layout) {
    return preview
        .playback()
        .content(
            PreviewPresentation.standard()
                .withSections(
                    Set.of(
                        PreviewPresentation.Section.SUBJECT_CONTROLS,
                        PreviewPresentation.Section.CAMERA_ACTIONS,
                        PreviewPresentation.Section.NAVIGATION_HELP,
                        PreviewPresentation.Section.TITLE,
                        PreviewPresentation.Section.PREPARATION_ACTIONS))
                .withLayout(layout)
                .withViewportHeight(PREVIEW_HEIGHT));
  }

  private static UiCommand<Void> command(Preview preview, Supplier<UiActionResult> action) {
    return new UiCommand<>() {
      public List<UiRead<?>> dependencies() {
        return List.of(preview.edited().state());
      }

      public UiAvailability availability() {
        return UiAvailability.READY;
      }

      public UiActionResult invoke(Void ignored) {
        return action.get();
      }
    };
  }

  private static ViewSpec frame(String key, ViewSpec content) {
    return Views.frame(
        key,
        new UiLayout.Frame(UiLayout.Offer.flexible(220, 340), 4, UiLayout.Alignment.START),
        content);
  }

  private static UiText text(String value) {
    return UiText.of(Component.literal(value));
  }
}
