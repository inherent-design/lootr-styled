package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.ReformRuntime;
import org.junit.jupiter.api.Test;

final class ReformLoaderRangeTest {
  @Test
  void actualLoaderEnvelopeAndEarlyQualifierGuardAgree() throws Exception {
    try (var input = ReformRuntime.class.getResourceAsStream(ReformRuntime.RESOURCE)) {
      var policy = ReformRuntime.read(input);
      assertEquals(
          java.util.Objects.requireNonNull(System.getProperty("styled.reformBaseline")),
          policy.baseline());
      assertEquals("0.9.0", policy.minimum());
      assertEquals("0.10.0", policy.maximumExclusive());
      java.util.List<String> declarations = new java.util.ArrayList<>();
      try (var descriptor = ReformRuntime.class.getResourceAsStream("/fabric.mod.json")) {
        assertNotNull(descriptor);
        var metadata =
            com.google.gson.JsonParser.parseString(
                    new String(descriptor.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))
                .getAsJsonObject();
        assertEquals("lootr_styled", metadata.get("id").getAsString());
        var dependency = metadata.getAsJsonObject("depends").get("reform");
        if (dependency.isJsonArray())
          dependency.getAsJsonArray().forEach(value -> declarations.add(value.getAsString()));
        else declarations.add(dependency.getAsString());
      }
      assertEquals(
          java.util.Set.of(">=0.9.0 <0.10.0", "=0.9.0-dev.5"), java.util.Set.copyOf(declarations));
      var ranges =
          new java.util.ArrayList<net.fabricmc.loader.api.metadata.version.VersionPredicate>();
      for (var declaration : declarations)
        ranges.add(net.fabricmc.loader.api.metadata.version.VersionPredicate.parse(declaration));
      assertEquals(java.util.Set.of("0.9.0-dev.5"), policy.development());
      assertTrue(loaderAdmits(ranges, policy.baseline()) && policy.admits(policy.baseline()));
      for (String version : new String[] {"0.9.0", "0.9.1", "0.9.99", "0.9.0+build.2"})
        assertTrue(loaderAdmits(ranges, version) && policy.admits(version));
      for (String version :
          new String[] {
            "0.8.0",
            "0.8.1",
            "0.8.2",
            "0.8.99",
            "0.8.0+build.2",
            "0.9.0-dev.1",
            "0.9.0-dev.2",
            "0.9.0-dev.3",
            "0.9.0-dev.4",
            "0.9.0-dev.5+build.1",
            "0.9.1-dev.1",
            "0.10.0",
            "0.10.0-rc.1",
            "0.5.99",
            "0.6.0",
            "0.6.1",
            "0.6.2",
            "0.6.2-dev.1",
            "0.7.0-dev.23",
            "0.7.0-dev.24",
            "0.7.0-dev.25",
            "0.7.0-dev.26",
            "0.7.0-dev.34",
            "0.7.0-dev.35",
            "0.7.0-dev.36",
            "0.7.0-dev.37",
            "0.7.0-dev.38",
            "0.7.0-dev.39",
            "0.7.0-dev.40",
            "0.7.0-dev.41",
            "0.7.0-dev.41+build.1",
            "0.7.1-dev.1",
            "0.7.0-rc.1",
            "0.7.0",
            "0.7.1",
            "0.8.0-dev.3",
            "0.8.0-dev.4",
            "0.8.0-rc.1",
            "0.8.0-dev.6",
            "0.8.0-dev.7",
            "0.8.0-dev.8",
            "0.8.0-dev.7+build.1",
            "0.8.0-dev.5",
            "0.8.0-rc.2",
            "0.9.0-rc.1",
            "0.6.0-dev.1",
            "0.6.0-dev.2",
            "0.6.0-dev.3",
            "0.6.0-dev.4",
            "0.6.0-dev.5",
            "0.6.0-dev.6",
            "0.6.1-dev.1"
          }) assertFalse(loaderAdmits(ranges, version) && policy.admits(version));
    }
  }

  private static boolean loaderAdmits(
      java.util.List<net.fabricmc.loader.api.metadata.version.VersionPredicate> ranges,
      String value)
      throws Exception {
    var version = net.fabricmc.loader.api.Version.parse(value);
    return ranges.stream().anyMatch(range -> range.test(version));
  }

  @Test
  void floorDevelopmentExceptionRequiresAnExactFabricAlternative() throws Exception {
    var stable = net.fabricmc.loader.api.metadata.version.VersionPredicate.parse(">=0.5.0 <0.6.0");
    var exact = net.fabricmc.loader.api.metadata.version.VersionPredicate.parse("=0.5.0-dev.7");
    var policy =
        new ReformRuntime.Policy("0.5.0-dev.7", "0.5.0", "0.6.0", java.util.Set.of("0.5.0-dev.7"));
    var admitted = net.fabricmc.loader.api.Version.parse("0.5.0-dev.7");
    assertFalse(stable.test(admitted));
    assertTrue(exact.test(admitted) && policy.admits(admitted.getFriendlyString()));
    assertFalse(exact.test(net.fabricmc.loader.api.Version.parse("0.5.0-dev.8")));
  }
}
