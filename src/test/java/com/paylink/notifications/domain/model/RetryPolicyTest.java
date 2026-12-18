package com.paylink.notifications.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link RetryPolicy}. */
class RetryPolicyTest {

  private static final Instant T0 = Instant.parse("2026-12-18T10:00:00Z");

  @Test
  void standardPolicyConfiguresThreeRetriesAtOneFiveAndFifteenMinutes() {
    RetryPolicy policy = RetryPolicy.standard();

    assertEquals(3, policy.maxRetries());
    assertTrue(policy.canRetry(0));
    assertTrue(policy.canRetry(1));
    assertTrue(policy.canRetry(2));
    assertFalse(policy.canRetry(3));
    assertFalse(policy.canRetry(-1));

    assertEquals(Duration.ofMinutes(1), policy.delayForRetry(1));
    assertEquals(Duration.ofMinutes(5), policy.delayForRetry(2));
    assertEquals(Duration.ofMinutes(15), policy.delayForRetry(3));

    assertEquals(T0.plus(Duration.ofMinutes(1)), policy.nextRetryAt(T0, 0));
    assertEquals(T0.plus(Duration.ofMinutes(5)), policy.nextRetryAt(T0, 1));
    assertEquals(T0.plus(Duration.ofMinutes(15)), policy.nextRetryAt(T0, 2));
    assertThrows(IllegalStateException.class, () -> policy.nextRetryAt(T0, 3));
  }

  @Test
  void reusesLastConfiguredDelayWhenFewerDelaysThanMaxRetries() {
    RetryPolicy policy = new RetryPolicy(3, List.of(Duration.ofSeconds(30)));

    assertEquals(Duration.ofSeconds(30), policy.delayForRetry(1));
    assertEquals(Duration.ofSeconds(30), policy.delayForRetry(2));
    assertEquals(Duration.ofSeconds(30), policy.delayForRetry(3));
    assertThrows(IllegalArgumentException.class, () -> policy.delayForRetry(0));
    assertThrows(IllegalArgumentException.class, () -> policy.delayForRetry(4));
  }

  @Test
  void rejectsInvalidRetryPolicyConfiguration() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new RetryPolicy(-1, List.of(Duration.ofMinutes(1))));
    assertThrows(
        IllegalArgumentException.class,
        () -> new RetryPolicy(3, List.of()));
    assertThrows(
        IllegalArgumentException.class,
        () -> new RetryPolicy(1, List.of(Duration.ZERO)));
    assertThrows(
        IllegalArgumentException.class,
        () -> new RetryPolicy(1, List.of(Duration.ofMinutes(-1))));
  }
}
