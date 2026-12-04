package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.ReformRuntime;
import org.junit.jupiter.api.Test;

final class ReformLoaderRangeTest {
  @Test
  void actualLoaderEnvelopeAndEarlyQualifierGuardAgree() throws Exception {
    try (var input = ReformRuntime.class.getResourceAsStream(ReformRuntime.RESOURCE)) {
      var policy = ReformRuntime.read(input);
      assertEquals("0.6.0-dev.5", policy.baseline());
      var range =
          net.fabricmc.loader.api.metadata.version.VersionPredicate.parse(
              ">=" + policy.minimum() + " <" + policy.maximumExclusive());
      assertTrue(policy.development().contains(policy.baseline()));
      var exact =
          net.fabricmc.loader.api.metadata.version.VersionPredicate.parse("=" + policy.baseline());
      assertTrue(
          exact.test(net.fabricmc.loader.api.Version.parse(policy.baseline()))
              && policy.admits(policy.baseline()));
      assertFalse(range.test(net.fabricmc.loader.api.Version.parse(policy.baseline())));
      for (String version : new String[] {"0.6.0", "0.6.1", "0.6.99"})
        assertTrue(
            range.test(net.fabricmc.loader.api.Version.parse(version)) && policy.admits(version));
      for (String version :
          new String[] {
            "0.5.99",
            "0.7.0",
            "0.7.0-rc.1",
            "0.6.0-dev.1",
            "0.6.0-dev.2",
            "0.6.0-dev.3",
            "0.6.0-dev.4",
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
