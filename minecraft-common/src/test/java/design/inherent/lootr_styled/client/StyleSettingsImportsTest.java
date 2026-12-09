package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.profile.ClientSettings;
import design.inherent.reform.definition.FieldPath;
import design.inherent.reform.edit.DraftNode;
import design.inherent.reform.importing.ImportInput;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

final class StyleSettingsImportsTest {
  @Test
  void bothDeclaredFormatsNormalizeOnlyTheKnownLegacySpelling() throws Exception {
    var path = FieldPath.ROOT.field("freshObjects");
    for (var format : StyleSettingsImports.formats()) {
      boolean envelope = format.id().toString().endsWith("schema_json");
      for (var raw : List.of("ON", "AUTO", "OFF", "On", "invalid")) {
        var values =
            "{\"enabled\":false,\"models\":\"missing:kept\",\"artwork\":\"lootr_styled:default\",\"freshObjects\":\""
                + raw
                + "\"}";
        var text = envelope ? "{\"schemaVersion\":1,\"values\":" + values + "}" : values;
        var original = text.getBytes(StandardCharsets.UTF_8);
        var input = new ImportInput("Test settings", original, StyleSettingsStore.MAXIMUM_BYTES);
        var draft = format.read(input).draft();
        assertArrayEquals(original, input.bytes());
        assertEquals(new DraftNode.Scalar(raw.equals("ON") ? "AUTO" : raw), draft.at(path));
        var inspected = draft.inspect(StyleSettingsStore.DEFINITION, StyleSettingsStore.LIMITS);
        if (raw.equals("ON") || raw.equals("AUTO") || raw.equals("OFF")) {
          var settings = inspected.candidate().orElseThrow().value();
          assertEquals(
              raw.equals("OFF") ? ClientSettings.Fresh.OFF : ClientSettings.Fresh.AUTO,
              settings.fresh());
          assertFalse(settings.enabled());
          assertEquals("missing:kept", settings.models().toString());
        } else assertTrue(inspected.candidate().isEmpty());
      }
    }
  }
}
