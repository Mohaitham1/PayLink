package com.paylink.notifications.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain aggregate representing a single channel notification and its delivery/retry lifecycle.
 */
public final class Notification {

  private final UUID id;
  private final UUID eventId;
  private final UUID customerId;
  private final UUID paymentId;
  private final NotificationChannel channel;
  private final NotificationType type;
  private final String reasonCode;
  private final RenderedNotificationMessage message;
  private final Instant createdAt;

  private NotificationStatus status;
  private int retryCount;
  private Instant nextRetryAt;
  private String lastError;
  private Instant updatedAt;

  private Notification(
      UUID id,
      UUID eventId,
      UUID customerId,
      UUID paymentId,
      NotificationChannel channel,
      NotificationType type,
      String reasonCode,
      RenderedNotificationMessage message,
      NotificationStatus status,
      int retryCount,
      Instant nextRetryAt,
      String lastError,
      Instant createdAt,
      Instant updatedAt) {
    this.id = Objects.requireNonNull(id, "id must not be null");
    this.eventId = eventId;
    this.customerId = Objects.requireNonNull(customerId, "customerId must not be null");
    this.paymentId = paymentId;
    this.channel = Objects.requireNonNull(channel, "channel must not be null");
    this.type = Objects.requireNonNull(type, "type must not be null");
    this.reasonCode = normalizeOptional(reasonCode);
    this.message = Objects.requireNonNull(message, "message must not be null");
    this.status = Objects.requireNonNull(status, "status must not be null");
    if (retryCount < 0) {
      throw new IllegalArgumentException("retryCount must not be negative");
    }
    this.retryCount = retryCount;
    this.nextRetryAt = nextRetryAt;
    this.lastError = normalizeOptional(lastError);
    this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    validateStateInvariants();
  }

  /**
   * Creates a new notification in {@link NotificationStatus#PENDING} ready for initial delivery.
   */
  public static Notification createPending(
      UUID id,
      UUID eventId,
      UUID customerId,
      UUID paymentId,
      NotificationChannel channel,
      NotificationType type,
      String reasonCode,
      RenderedNotificationMessage message,
      Instant createdAt) {
    return new Notification(
        id,
        eventId,
        customerId,
        paymentId,
        channel,
        type,
        reasonCode,
        message,
        NotificationStatus.PENDING,
        0,
        null,
        null,
        createdAt,
        createdAt);
  }

  /** Reconstitutes an existing notification from persisted state. */
  public static Notification reconstitute(
      UUID id,
      UUID eventId,
      UUID customerId,
      UUID paymentId,
      NotificationChannel channel,
      NotificationType type,
      String reasonCode,
      RenderedNotificationMessage message,
      NotificationStatus status,
      int retryCount,
      Instant nextRetryAt,
      String lastError,
      Instant createdAt,
      Instant updatedAt) {
    return new Notification(
        id,
        eventId,
        customerId,
        paymentId,
        channel,
        type,
        reasonCode,
        message,
        status,
        retryCount,
        nextRetryAt,
        lastError,
        createdAt,
        updatedAt);
  }

  /** Marks this notification as successfully delivered at {@code sentAt}. */
  public void markSent(Instant sentAt) {
    Objects.requireNonNull(sentAt, "sentAt must not be null");
    ensureTransitionAllowed(NotificationStatus.SENT);
    if (status == NotificationStatus.FAILED) {
      retryCount++;
    }
    status = NotificationStatus.SENT;
    nextRetryAt = null;
    lastError = null;
    updatedAt = sentAt;
  }

  /**
   * Records a failed delivery attempt and updates retry scheduling according to {@code policy}.
   *
   * <p>An initial failure from {@code PENDING} moves the notification to {@code FAILED} with
   * {@code retryCount = 0} (unless {@code maxRetries == 0}, in which case it becomes
   * {@code UNDELIVERED}). Subsequent failures increment {@code retryCount} and transition to
   * {@code UNDELIVERED} once {@code maxRetries} is reached.
   */
  public void recordFailure(String errorMessage, Instant failedAt, RetryPolicy policy) {
    Objects.requireNonNull(failedAt, "failedAt must not be null");
    Objects.requireNonNull(policy, "policy must not be null");
    if (errorMessage == null || errorMessage.isBlank()) {
      throw new IllegalArgumentException("errorMessage must not be blank");
    }
    if (status.isTerminal()) {
      throw new IllegalStateException(
          "Cannot record delivery failure for terminal status: " + status);
    }

    if (status == NotificationStatus.PENDING) {
      ensureTransitionAllowed(NotificationStatus.FAILED);
      status = NotificationStatus.FAILED;
      if (policy.canRetry(0)) {
        nextRetryAt = policy.nextRetryAt(failedAt, 0);
      } else {
        ensureTransitionAllowed(NotificationStatus.UNDELIVERED);
        status = NotificationStatus.UNDELIVERED;
        nextRetryAt = null;
      }
    } else {
      if (!policy.canRetry(retryCount)) {
        throw new IllegalStateException(
            "Retry limit already reached: retryCount=" + retryCount);
      }
      int nextRetryCount = retryCount + 1;
      if (policy.canRetry(nextRetryCount)) {
        ensureTransitionAllowed(NotificationStatus.FAILED);
        retryCount = nextRetryCount;
        status = NotificationStatus.FAILED;
        nextRetryAt = policy.nextRetryAt(failedAt, retryCount);
      } else {
        ensureTransitionAllowed(NotificationStatus.UNDELIVERED);
        retryCount = nextRetryCount;
        status = NotificationStatus.UNDELIVERED;
        nextRetryAt = null;
      }
    }

    lastError = errorMessage.trim();
    updatedAt = failedAt;
  }

  /** Returns true when this notification is in {@code FAILED} and due for retry at {@code now}. */
  public boolean isRetryDue(Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    return status == NotificationStatus.FAILED
        && nextRetryAt != null
        && !nextRetryAt.isAfter(now);
  }

  private void ensureTransitionAllowed(NotificationStatus next) {
    if (!status.canTransitionTo(next)) {
      throw new IllegalStateException(
          "Invalid notification status transition: " + status + " -> " + next);
    }
  }

  private void validateStateInvariants() {
    if (status == NotificationStatus.PENDING && retryCount != 0) {
      throw new IllegalArgumentException("PENDING notification must have retryCount=0");
    }
    if (status == NotificationStatus.PENDING && nextRetryAt != null) {
      throw new IllegalArgumentException("PENDING notification must not have nextRetryAt");
    }
    if (status.isTerminal() && nextRetryAt != null) {
      throw new IllegalArgumentException("Terminal notification must not have nextRetryAt");
    }
  }

  private static String normalizeOptional(String value) {
    return (value == null || value.isBlank()) ? null : value.trim();
  }

  public UUID getId() {
    return id;
  }

  public UUID getEventId() {
    return eventId;
  }

  public UUID getCustomerId() {
    return customerId;
  }

  public UUID getPaymentId() {
    return paymentId;
  }

  public NotificationChannel getChannel() {
    return channel;
  }

  public NotificationType getType() {
    return type;
  }

  public String templateCode() {
    return type.templateCode();
  }

  public String getReasonCode() {
    return reasonCode;
  }

  public RenderedNotificationMessage getMessage() {
    return message;
  }

  public NotificationStatus getStatus() {
    return status;
  }

  public int getRetryCount() {
    return retryCount;
  }

  public Instant getNextRetryAt() {
    return nextRetryAt;
  }

  public String getLastError() {
    return lastError;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
