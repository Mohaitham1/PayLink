package com.paylink.notifications.application.port;

import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.RenderedNotificationMessage;
import java.util.Objects;
import java.util.UUID;

/** Driven port for delivering a notification over a single {@link NotificationChannel}. */
public interface NotificationSender {

  /** Returns the channel handled by this sender implementation. */
  NotificationChannel channel();

  /** Attempts to deliver the notification and returns the delivery outcome. */
  DeliveryResult send(DeliveryCommand command);

  /**
   * Channel-agnostic delivery command.
   *
   * @param notificationId notification identifier
   * @param customerId recipient customer identifier
   * @param destination channel-specific target (for example phone number for SMS)
   * @param message rendered title and body
   */
  record DeliveryCommand(
      UUID notificationId,
      UUID customerId,
      String destination,
      RenderedNotificationMessage message) {

    /** Validates required command fields. */
    public DeliveryCommand {
      Objects.requireNonNull(notificationId, "notificationId must not be null");
      Objects.requireNonNull(customerId, "customerId must not be null");
      if (destination == null || destination.isBlank()) {
        throw new IllegalArgumentException("destination must not be blank");
      }
      destination = destination.trim();
      Objects.requireNonNull(message, "message must not be null");
    }
  }

  /**
   * Outcome returned by a notification sender.
   *
   * @param delivered true when delivery succeeded
   * @param errorMessage diagnostic failure description when {@code delivered} is false
   */
  record DeliveryResult(boolean delivered, String errorMessage) {

    /** Validates delivery result invariants. */
    public DeliveryResult {
      if (delivered) {
        errorMessage = null;
      } else if (errorMessage == null || errorMessage.isBlank()) {
        errorMessage = "Notification delivery failed";
      } else {
        errorMessage = errorMessage.trim();
      }
    }

    /** Creates a successful delivery result. */
    public static DeliveryResult succeeded() {
      return new DeliveryResult(true, null);
    }

    /** Creates a failed delivery result with an error message. */
    public static DeliveryResult failed(String errorMessage) {
      return new DeliveryResult(false, errorMessage);
    }
  }
}
