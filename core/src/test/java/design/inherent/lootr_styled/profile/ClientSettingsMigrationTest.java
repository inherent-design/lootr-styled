package design.inherent.lootr_styled.profile;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

final class ClientSettingsMigrationTest {
  @Test
  void potTexturesDefaultAutoRoundTripOffAndRejectUnknownModes() {
    var old = ClientSettings.parse("{\"format\":1}".getBytes(StandardCharsets.UTF_8));
    assertEquals(ClientSettings.PotTextures.AUTO, old.potTextures());
    var off =
        new ClientSettings(
            true, old.models(), old.artwork(), old.fresh(), ClientSettings.PotTextures.OFF);
    assertEquals(off, ClientSettings.parse(off.toJson().getBytes(StandardCharsets.UTF_8)));
    for (var value : List.of("ON", "on", "auto", "AUTO ", ""))
      assertThrows(
          IllegalArgumentException.class,
          () ->
              ClientSettings.parse(
                  ("{\"format\":1,\"potTextures\":\"" + value + "\"}")
                      .getBytes(StandardCharsets.UTF_8)));
  }

  private static byte[] settings(String fresh) {
    return ClientSettings.STARTER
        .replace("\"freshObjects\": \"AUTO\"", "\"freshObjects\": \"" + fresh + "\"")
        .getBytes(StandardCharsets.UTF_8);
  }

  @Test
  void legacyOnBecomesAutoAndOnlyTwoLiveModesRemain() {
    assertEquals(
        List.of("AUTO", "OFF"),
        Arrays.stream(ClientSettings.Fresh.values()).map(Enum::name).toList());
    var original = settings("ON");
    var copy = original.clone();
    var migrated = ClientSettings.parse(original);
    assertEquals(ClientSettings.Fresh.AUTO, migrated.fresh());
    assertArrayEquals(copy, original);
    assertTrue(migrated.toJson().contains("\"freshObjects\": \"AUTO\""));
    assertEquals(
        migrated, ClientSettings.parse(migrated.toJson().getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  void offAndUnknownValuesAreNotCoerced() {
    assertEquals(ClientSettings.Fresh.OFF, ClientSettings.parse(settings("OFF")).fresh());
    for (var invalid : List.of("On", "on", "unknown", "", "AUTO "))
      assertThrows(IllegalArgumentException.class, () -> ClientSettings.parse(settings(invalid)));
  }
}
