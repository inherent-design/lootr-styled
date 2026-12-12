package design.inherent.lootr_styled.client;

import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.DocumentId;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.definition.Schema;
import design.inherent.reform.edit.DraftLimits;
import design.inherent.reform.edit.DraftNode;
import design.inherent.reform.importing.ImportCatalog;
import design.inherent.reform.importing.ImportFormat;
import design.inherent.reform.importing.ImportInput;
import design.inherent.reform.importing.JsonImportFormat;
import design.inherent.reform.serialization.JsonInputException;
import java.util.List;

/** The supported document formats with the same narrow legacy migration as native settings. */
final class StyleSettingsImports {
  private static final FieldPath FRESH = FieldPath.ROOT.field("freshObjects");
  private static final FieldPath POT_TEXTURES = FieldPath.ROOT.field("potTextures");

  private StyleSettingsImports() {}

  static ImportCatalog<ClientSettings> catalog() {
    return new ImportCatalog<>(StyleSettingsStore.DEFINITION, List.of(), formats());
  }

  static List<ImportFormat<ClientSettings>> formats() {
    return JsonImportFormat.documentFormats(
            StyleSettingsStore.DEFINITION,
            StyleSettingsStore.LIMITS,
            DraftLimits.CONFIGURATION,
            ImportFormat.InvalidDraftPolicy.ALLOW_REPAIRABLE)
        .stream()
        .map(StyleSettingsImports::migrate)
        .toList();
  }

  private static ImportFormat<ClientSettings> migrate(ImportFormat<ClientSettings> original) {
    return new ImportFormat<>() {
      public DocumentId id() {
        return original.id();
      }

      public Schema<ClientSettings> schema() {
        return original.schema();
      }

      public String label() {
        return original.label();
      }

      public int maximumBytes() {
        return original.maximumBytes();
      }

      public InvalidDraftPolicy invalidDraftPolicy() {
        return original.invalidDraftPolicy();
      }

      public Decoded read(ImportInput input) throws JsonInputException {
        var decoded = original.read(input);
        var draft = decoded.draft();
        if (draft.at(FRESH) instanceof DraftNode.Scalar value && value.raw().equals("ON")) {
          draft = draft.change(FRESH, ignored -> new DraftNode.Scalar("AUTO"));
        }
        if (draft.at(POT_TEXTURES) instanceof DraftNode.Missing) {
          draft = draft.change(POT_TEXTURES, ignored -> new DraftNode.Scalar("AUTO"));
        }
        return new Decoded(draft, decoded.sourceSchemaVersion());
      }
    };
  }
}
