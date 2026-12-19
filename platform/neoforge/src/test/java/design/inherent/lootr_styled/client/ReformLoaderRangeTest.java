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
      assertTrue(policy.development().isEmpty());
      String metadata;
      try (var declaration =
          ReformRuntime.class.getResourceAsStream("/META-INF/neoforge.mods.toml")) {
        assertNotNull(declaration);
        metadata = new String(declaration.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
      }
      var matched =
          java.util.regex.Pattern.compile(
                  "modId=\"reform\"\\s*type=\"required\"\\s*versionRange=\"([^\"]+)\"")
              .matcher(metadata);
      assertTrue(matched.find(), "Actual generated re:form loader declaration is absent");
      var range =
          org.apache.maven.artifact.versioning.VersionRange.createFromVersionSpec(matched.group(1));
      assertTrue(
          range.containsVersion(
                  new org.apache.maven.artifact.versioning.DefaultArtifactVersion(
                      policy.baseline()))
              && policy.admits(policy.baseline()));
      for (String version : new String[] {"0.9.0", "0.9.1", "0.9.99", "0.9.0+build.2"})
        assertTrue(
            range.containsVersion(
                    new org.apache.maven.artifact.versioning.DefaultArtifactVersion(version))
                && policy.admits(version));
      assertTrue(
          range.containsVersion(
              new org.apache.maven.artifact.versioning.DefaultArtifactVersion("0.10.0-rc.1")));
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
            "0.9.0-dev.5",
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
