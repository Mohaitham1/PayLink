package com.paylink.notifications.infrastructure.messaging;

import com.paylink.notifications.application.model.PaymentNotificationEvent;
import com.paylink.notifications.application.service.NotificationEventHandler;
import com.paylink.notifications.domain.model.NotificationType;
import com.paylink.notifications.infrastructure.messaging.PaymentEventMessage.Payload;
import java.math.BigDecimal;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * RabbitMQ consumer listening to payment completion and failure events and delegating to {@link
 * NotificationEventHandler}.
 */
@Component
public class PaymentNotificationRabbitListener {

  private static final Logger log =
      LoggerFactory.getLogger(PaymentNotificationRabbitListener.class);

  private final NotificationEventHandler eventHandler;

  /** Creates the RabbitMQ listener. */
  public PaymentNotificationRabbitListener(NotificationEventHandler eventHandler) {
    this.eventHandler = Objects.requireNonNull(eventHandler, "eventHandler must not be null");
  }

  /**
   * Consumes {@code payment.completed.v1} and {@code payment.failed.v1} messages from the
   * notifications queue. Malformed or unsupported messages are rejected to the dead-letter queue
   * without requeue.
   */
  @RabbitListener(queues = "${paylink.notifications.queue:notifications.payment-events.q}")
  public void onPaymentEvent(PaymentEventMessage message) {
    if (message == null || message.payload() == null || message.eventId() == null) {
      log.warn("Rejected malformed payment event message with missing envelope or payload");
      throw new AmqpRejectAndDontRequeueException("Malformed payment event message");
    }

    NotificationType notificationType = resolveNotificationType(message.eventType());
    Payload payload = message.payload();
    BigDecimal amount =
        payload.totalAmount() != null ? payload.totalAmount() : payload.billAmount();

    try {
      PaymentNotificationEvent event =
          new PaymentNotificationEvent(
              message.eventId(),
              payload.paymentId(),
              payload.customerId(),
              payload.paymentReference(),
              notificationType,
              amount,
              payload.billerName(),
              payload.failureReason());
      eventHandler.handle(event);
    } catch (IllegalArgumentException | NullPointerException exception) {
      log.warn(
          "Rejected invalid payment event message eventId={} eventType={}",
          message.eventId(),
          message.eventType(),
          exception);
      throw new AmqpRejectAndDontRequeueException("Invalid payment event payload", exception);
    }
  }

  private static NotificationType resolveNotificationType(String eventType) {
    if (RabbitMqNotificationConfig.ROUTING_KEY_PAYMENT_COMPLETED.equals(eventType)) {
      return NotificationType.PAYMENT_COMPLETED;
    }
    if (RabbitMqNotificationConfig.ROUTING_KEY_PAYMENT_FAILED.equals(eventType)) {
      return NotificationType.PAYMENT_FAILED;
    }
    throw new AmqpRejectAndDontRequeueException("Unsupported payment eventType: " + eventType);
  }
}
