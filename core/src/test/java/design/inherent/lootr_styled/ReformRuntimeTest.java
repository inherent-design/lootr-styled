package design.inherent.lootr_styled;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

final class ReformRuntimeTest {
  @Test
  void reviewedReleaseCandidateIsAnExactExceptionWithinTheStableFamily() {
    var policy = new ReformRuntime.Policy("0.8.0-rc.1", "0.8.0", "0.9.0", Set.of("0.8.0-rc.1"));
    assertTrue(policy.admits("0.8.0-rc.1"));
    assertTrue(policy.admits("0.8.0"));
    for (String version :
        new String[] {"0.8.0-rc.2", "0.8.0-rc.1+build.1", "0.8.0-dev.5", "0.8.0-beta.1", "0.9.0"})
      assertFalse(policy.admits(version));
    assertThrows(
        IllegalArgumentException.class,
        () -> new ReformRuntime.Policy("0.8.0", "0.8.0", "0.9.0", Set.of("0.9.0-rc.1")));
  }

  private final ReformRuntime.Policy policy =
      new ReformRuntime.Policy("0.5.0", "0.5.0", "0.6.0", Set.of());

  @Test
  void stableFamilyAllowsAttemptsWithoutMovingTheEngineeringPin() {
    for (String version : new String[] {"0.5.0", "0.5.1", "0.5.999", "0.5.1+build.2"})
      assertTrue(policy.admits(version), version);
    assertEquals("0.5.0", policy.baseline());
    for (String version : new String[] {"0.4.99", "0.6.0", "0.6.1", "1.0.0"})
      assertFalse(policy.admits(version), version);
  }

  @Test
  void qualifiersAndUnknownProviderSchemesDoNotBecomeStablePatches() {
    for (String version :
        new String[] {
          "0.5.1-dev.1",
          "0.5.1-beta",
          "0.5.1-rc.1",
          "0.6.0-rc.1",
          "0.5.1-SNAPSHOT",
          "v0.5.1",
          "0.5.1-neoforge-1.21.1",
          "0.5",
          "0.05.1",
          "0.5.01",
          "0.5.1+",
          "0.5.1+test..2",
          "999999999999.5.0",
          "0.5.1\n",
          "x".repeat(161)
        }) assertFalse(policy.admits(version), version);
    assertFalse(policy.admits(null));
  }

  @Test
  void developmentExceptionsAreExactAndBelongToTheDeclaredFamily() {
    var reviewed = new ReformRuntime.Policy("0.5.0-dev.7", "0.5.0", "0.6.0", Set.of("0.5.0-dev.7"));
    assertTrue(reviewed.admits("0.5.0-dev.7"));
    assertFalse(reviewed.admits("0.5.0-dev.8"));
    assertFalse(reviewed.admits("0.5.1-dev.7"));
    assertThrows(
        IllegalArgumentException.class,
        () -> new ReformRuntime.Policy("0.5.0", "0.5.0", "0.6.0", Set.of("0.6.0-dev.7")));
    assertThrows(
        IllegalArgumentException.class,
        () -> new ReformRuntime.Policy("0.5.0-dev.7", "0.5.0", "0.6.0", Set.of()));
  }

  @Test
  void missingOrRefusedMandatoryLibraryNeverEntersRegistration() {
    var calls = new AtomicInteger();
    for (var version :
        java.util.List.of(
            Optional.<String>empty(), Optional.of("0.6.0-rc.1"), Optional.of("0.5.1-dev.1"))) {
      var failure =
          assertThrows(
              IllegalStateException.class, () -> policy.start(version, calls::incrementAndGet));
      assertTrue(failure.getMessage().contains("reform.runtime_refused"));
      assertTrue(failure.getMessage().contains("Install a compatible re:form"));
      assertTrue(failure.getMessage().contains("Disabling Fresh Objects cannot bypass"));
    }
    assertEquals(0, calls.get());
    policy.start(Optional.of("0.5.0"), calls::incrementAndGet);
    assertEquals(1, calls.get());
  }

  @Test
  void enteredLinkageFailureRetainsItsOriginalCauseAndDoesNotRetry() {
    var calls = new AtomicInteger();
    var original = new NoSuchMethodError("missing provider contract");
    var failure =
        assertThrows(
            IllegalStateException.class,
            () ->
                policy.start(
                    Optional.of("0.5.1"),
                    () -> {
                      calls.incrementAndGet();
                      throw original;
                    }));
    assertSame(original, failure.getCause());
    assertEquals(1, calls.get());
    assertTrue(failure.getMessage().contains("reform.linkage_failed"));
    assertTrue(failure.getMessage().contains("Registration may have begun"));
    var memory = new OutOfMemoryError("owned failure");
    assertSame(
        memory,
        assertThrows(
            OutOfMemoryError.class,
            () ->
                policy.start(
                    Optional.of("0.5.0"),
                    () -> {
                      throw memory;
                    })));
  }

  @Test
  void packagedPolicyMustBeCompleteAndReadable() throws IOException {
    String source = "baseline=0.5.0\nminimum=0.5.0\nmaximumExclusive=0.6.0\ndevelopment=\n";
    assertEquals(
        policy,
        ReformRuntime.read(new ByteArrayInputStream(source.getBytes(StandardCharsets.ISO_8859_1))));
    assertThrows(IOException.class, () -> ReformRuntime.read(null));
    assertThrows(
        IOException.class,
        () ->
            ReformRuntime.read(
                new ByteArrayInputStream(
                    "baseline=0.5.0\n".getBytes(StandardCharsets.ISO_8859_1))));
    assertThrows(
        IllegalArgumentException.class,
        () -> new ReformRuntime.Policy("0.5.0", "0.6.0", "0.5.0", Set.of()));
  }
}
