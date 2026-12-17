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
      assertEquals("0.8.0", policy.minimum());
      var range =
          net.fabricmc.loader.api.metadata.version.VersionPredicate.parse(
              ">=" + policy.minimum() + " <" + policy.maximumExclusive());
      assertEquals(java.util.Set.of(), policy.development());
      assertTrue(
          range.test(net.fabricmc.loader.api.Version.parse(policy.baseline()))
              && policy.admits(policy.baseline()));
      for (String version : new String[] {"0.8.0", "0.8.1", "0.8.99", "0.8.0+build.2"})
        assertTrue(
            range.test(net.fabricmc.loader.api.Version.parse(version)) && policy.admits(version));
      for (String version :
          new String[] {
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
            "0.9.0",
            "0.9.0-rc.1",
            "0.6.0-dev.1",
            "0.6.0-dev.2",
            "0.6.0-dev.3",
            "0.6.0-dev.4",
            "0.6.0-dev.5",
            "0.6.0-dev.6",
            "0.6.1-dev.1"
          })
        assertFalse(
            range.test(net.fabricmc.loader.api.Version.parse(version)) && policy.admits(version));
    }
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
