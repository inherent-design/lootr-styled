package design.inherent.lootr_styled.client;

import static org.junit.jupiter.api.Assertions.*;

import design.inherent.lootr_styled.ReformRuntime;
import org.junit.jupiter.api.Test;

final class ReformLoaderRangeTest {
  @Test
  void actualLoaderEnvelopeAndEarlyQualifierGuardAgree() throws Exception {
    try (var input = ReformRuntime.class.getResourceAsStream(ReformRuntime.RESOURCE)) {
      var policy = ReformRuntime.read(input);
      assertEquals("0.6.0", policy.baseline());
      assertTrue(policy.development().isEmpty());
      var range =
          org.apache.maven.artifact.versioning.VersionRange.createFromVersionSpec(
              "[" + policy.minimum() + "," + policy.maximumExclusive() + ")");
      assertTrue(
          range.containsVersion(
                  new org.apache.maven.artifact.versioning.DefaultArtifactVersion(
                      policy.baseline()))
              && policy.admits(policy.baseline()));
      for (String version : new String[] {"0.6.0", "0.6.1", "0.6.99"})
        assertTrue(
            range.containsVersion(
                    new org.apache.maven.artifact.versioning.DefaultArtifactVersion(version))
                && policy.admits(version));
      assertTrue(
          range.containsVersion(
              new org.apache.maven.artifact.versioning.DefaultArtifactVersion("0.7.0-rc.1")));
      for (String version :
          new String[] {
            "0.5.99",
            "0.7.0",
            "0.7.0-rc.1",
            "0.6.0-dev.1",
            "0.6.0-dev.2",
            "0.6.0-dev.3",
            "0.6.0-dev.4",
            "0.6.0-dev.5",
            "0.6.0-dev.6",
            "0.6.1-dev.1"
          })
        assertFalse(
            range.containsVersion(
                    new org.apache.maven.artifact.versioning.DefaultArtifactVersion(version))
                && policy.admits(version));
    }
  }

  @Test
  void exactDevelopmentExceptionUsesTheExistingMavenEnvelope() throws Exception {
    var range =
        org.apache.maven.artifact.versioning.VersionRange.createFromVersionSpec("[0.5.0,0.6.0)");
    var policy =
        new ReformRuntime.Policy("0.5.0-dev.7", "0.5.0", "0.6.0", java.util.Set.of("0.5.0-dev.7"));
    assertTrue(
        range.containsVersion(
            new org.apache.maven.artifact.versioning.DefaultArtifactVersion("0.5.0-dev.7")));
    assertTrue(policy.admits("0.5.0-dev.7"));
    assertFalse(policy.admits("0.5.0-dev.8"));
  }
}
