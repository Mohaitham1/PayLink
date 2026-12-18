package com.paylink.notifications.infrastructure.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.paylink.notifications.application.model.PaymentNotificationEvent;
import com.paylink.notifications.application.service.NotificationEventHandler;
import com.paylink.notifications.domain.model.NotificationType;
import com.paylink.notifications.infrastructure.messaging.PaymentEventMessage.Payload;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

/** Unit tests for {@link PaymentNotificationRabbitListener}. */
@ExtendWith(MockitoExtension.class)
class PaymentNotificationRabbitListenerTest {

  @Mock private NotificationEventHandler eventHandler;

  @InjectMocks private PaymentNotificationRabbitListener listener;

  @Test
  void mapsCompletedAndFailedRabbitMessagesIntoInternalEvents() {
    UUID eventId = UUID.randomUUID();
    UUID paymentId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();

    PaymentEventMessage completedMessage =
        new PaymentEventMessage(
            eventId,
            "payment.completed.v1",
            1,
            Instant.now(),
            "PAYMENT",
            paymentId.toString(),
            paymentId.toString(),
            new Payload(
                paymentId,
                customerId,
                null,
                "PL-20261218-101010",
                "Completed",
                new BigDecimal("350.00"),
                new BigDecimal("2.50"),
                new BigDecimal("352.50"),
                "ElectroCo",
                null));

    listener.onPaymentEvent(completedMessage);

    ArgumentCaptor<PaymentNotificationEvent> captor =
        ArgumentCaptor.forClass(PaymentNotificationEvent.class);
    verify(eventHandler).handle(captor.capture());
    PaymentNotificationEvent handled = captor.getValue();
    assertEquals(eventId, handled.eventId());
    assertEquals(paymentId, handled.paymentId());
    assertEquals(customerId, handled.customerId());
    assertEquals(NotificationType.PAYMENT_COMPLETED, handled.type());
    assertEquals(new BigDecimal("352.50"), handled.amount());
    assertEquals("ElectroCo", handled.billerName());
  }

  @Test
  void rejectsMalformedOrUnsupportedMessagesWithoutRequeue() {
    PaymentEventMessage unsupported =
        new PaymentEventMessage(
            UUID.randomUUID(),
            "payment.unknown.v1",
            1,
            Instant.now(),
            "PAYMENT",
            "id",
            "id",
            new Payload(
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                "PL-1",
                "Unknown",
                new BigDecimal("50.00"),
                BigDecimal.ZERO,
                new BigDecimal("50.00"),
                "ElectroCo",
                null));

    assertThrows(
        AmqpRejectAndDontRequeueException.class, () -> listener.onPaymentEvent(null));
    assertThrows(
        AmqpRejectAndDontRequeueException.class, () -> listener.onPaymentEvent(unsupported));
    verifyNoInteractions(eventHandler);
  }
}
