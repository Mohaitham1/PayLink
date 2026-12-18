package com.paylink.notifications.api.dto;

import com.paylink.notifications.application.model.NotificationView;
import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.NotificationStatus;
import com.paylink.notifications.domain.model.NotificationType;
import java.time.Instant;
import java.util.UUID;

/** Request and response DTOs exposed by the Notifications API. */
public final class NotificationDtos {

  private NotificationDtos() {}

  /** Public API representation of a customer notification record. */
  public record NotificationResponse(
      UUID id,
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
      Instant createdAt,
      Instant updatedAt) {

    /** Maps an application {@link NotificationView} to the REST DTO. */
    public static NotificationResponse from(NotificationView view) {
      return new NotificationResponse(
          view.id(),
          view.paymentId(),
          view.channel(),
          view.type(),
          view.templateCode(),
          view.reasonCode(),
          view.title(),
          view.body(),
          view.status(),
          view.retryCount(),
          view.nextRetryAt(),
          view.createdAt(),
          view.updatedAt());
    }
  }
}
