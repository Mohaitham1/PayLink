package com.paylink.notifications.application.model;

import com.paylink.notifications.domain.model.Notification;
import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.NotificationStatus;
import com.paylink.notifications.domain.model.NotificationType;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable read view of a {@link Notification} exposed by {@code NotificationQueryService}.
 */
public record NotificationView(
    UUID id,
    UUID eventId,
    UUID customerId,
    UUID paymentId,
    NotificationChannel channel,
    NotificationType type,
    String templateCode,
    String reasonCode,
    String title,
    String body,
    NotificationStatus status,
    int retryCount,
    Instant nextRetryAt,
    String lastError,
    Instant createdAt,
    Instant updatedAt) {

  /** Maps a domain {@link Notification} aggregate to an application read view. */
  public static NotificationView from(Notification notification) {
    Objects.requireNonNull(notification, "notification must not be null");
    return new NotificationView(
        notification.getId(),
        notification.getEventId(),
        notification.getCustomerId(),
        notification.getPaymentId(),
        notification.getChannel(),
        notification.getType(),
        notification.templateCode(),
        notification.getReasonCode(),
        notification.getMessage().title(),
        notification.getMessage().body(),
        notification.getStatus(),
        notification.getRetryCount(),
        notification.getNextRetryAt(),
        notification.getLastError(),
        notification.getCreatedAt(),
        notification.getUpdatedAt());
  }
}
