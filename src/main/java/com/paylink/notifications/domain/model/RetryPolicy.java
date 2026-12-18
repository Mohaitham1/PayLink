package com.paylink.notifications.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Policy governing notification retry limits and backoff delays.
 *
 * @param maxRetries maximum number of retry attempts after the initial send fails
 * @param retryDelays positive delay durations indexed by retry attempt
 */
public record RetryPolicy(int maxRetries, List<Duration> retryDelays) {

  /** Standard PayLink retry count per FR-23. */
  public static final int DEFAULT_MAX_RETRIES = 3;

  /** Validates retry policy invariants and defensively copies the delay list. */
  public RetryPolicy {
    if (maxRetries < 0) {
      throw new IllegalArgumentException("maxRetries must not be negative");
    }
    Objects.requireNonNull(retryDelays, "retryDelays must not be null");
    retryDelays = List.copyOf(retryDelays);
    if (maxRetries > 0 && retryDelays.isEmpty()) {
      throw new IllegalArgumentException(
          "retryDelays must not be empty when maxRetries is positive");
    }
    for (Duration delay : retryDelays) {
      if (delay == null || delay.isZero() || delay.isNegative()) {
        throw new IllegalArgumentException("Each retry delay must be positive");
      }
    }
  }

  /** Returns the standard FR-23 policy: 3 retries after 1, 5, and 15 minutes. */
  public static RetryPolicy standard() {
    return new RetryPolicy(
        DEFAULT_MAX_RETRIES,
        List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15)));
  }

  /** Returns true when another retry attempt is permitted after {@code currentRetryCount}. */
  public boolean canRetry(int currentRetryCount) {
    return currentRetryCount >= 0 && currentRetryCount < maxRetries;
  }

  /**
   * Returns the delay for the 1-based {@code retryNumber}. If fewer delays are configured than
   * {@code maxRetries}, the last configured delay is reused.
   */
  public Duration delayForRetry(int retryNumber) {
    if (retryNumber < 1 || retryNumber > maxRetries) {
      throw new IllegalArgumentException(
          "retryNumber must be between 1 and " + maxRetries + ", got " + retryNumber);
    }
    int index = Math.min(retryNumber - 1, retryDelays.size() - 1);
    return retryDelays.get(index);
  }

  /** Computes the scheduled instant for the next retry after a failure at {@code failedAt}. */
  public Instant nextRetryAt(Instant failedAt, int currentRetryCount) {
    Objects.requireNonNull(failedAt, "failedAt must not be null");
    if (!canRetry(currentRetryCount)) {
      throw new IllegalStateException(
          "No retries remaining for retryCount=" + currentRetryCount);
    }
    return failedAt.plus(delayForRetry(currentRetryCount + 1));
  }
}
