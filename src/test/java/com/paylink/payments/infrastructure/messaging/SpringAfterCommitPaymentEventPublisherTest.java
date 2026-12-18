package com.paylink.payments.infrastructure.messaging;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import com.paylink.payments.application.event.PaymentOutcomeEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.ApplicationEventPublisher;

/** Unit tests for {@link SpringAfterCommitPaymentEventPublisher}. */
@ExtendWith(MockitoExtension.class)
class SpringAfterCommitPaymentEventPublisherTest {

  @Mock private ApplicationEventPublisher applicationEventPublisher;
  @Mock private RabbitTemplate rabbitTemplate;

  @Test
  void publishesVersionedEnvelopeToConfiguredExchangeAndRoutingKey() {
    SpringAfterCommitPaymentEventPublisher publisher =
        new SpringAfterCommitPaymentEventPublisher(
            applicationEventPublisher, rabbitTemplate, "paylink.events");

    PaymentOutcomeEvent event =
        PaymentOutcomeEvent.completed(
            UUID.randomUUID(),
            UUID.randomUUID(),
            null,
            "PL-20261218-555555",
            new BigDecimal("350.00"),
            new BigDecimal("2.50"),
            new BigDecimal("352.50"),
            "ElectroCo",
            Instant.parse("2026-12-18T12:00:00Z"));

    publisher.publish(event);
    verify(applicationEventPublisher).publishEvent(event);

    publisher.onAfterCommit(event);

    ArgumentCaptor<PaymentEventEnvelope> envelopeCaptor =
        ArgumentCaptor.forClass(PaymentEventEnvelope.class);
    verify(rabbitTemplate)
        .convertAndSend(eq("paylink.events"), eq("payment.completed.v1"), envelopeCaptor.capture());

    PaymentEventEnvelope envelope = envelopeCaptor.getValue();
    assertEquals(event.eventId(), envelope.eventId());
    assertEquals("payment.completed.v1", envelope.eventType());
    assertEquals(1, envelope.schemaVersion());
    assertEquals("PAYMENT", envelope.aggregateType());
    assertEquals(event.paymentId().toString(), envelope.aggregateId());
    assertEquals("ElectroCo", envelope.payload().billerName());
  }

  @Test
  void swallowsBrokerOutageSoCommittedPaymentIsNeverRolledBack() {
    SpringAfterCommitPaymentEventPublisher publisher =
        new SpringAfterCommitPaymentEventPublisher(
            applicationEventPublisher, rabbitTemplate, "paylink.events");
    doThrow(new AmqpConnectException(new RuntimeException("Broker down")))
        .when(rabbitTemplate)
        .convertAndSend(any(String.class), any(String.class), any(Object.class));

    PaymentOutcomeEvent event =
        PaymentOutcomeEvent.failed(
            UUID.randomUUID(),
            UUID.randomUUID(),
            null,
            "PL-20261218-666666",
            new BigDecimal("100.00"),
            new BigDecimal("1.50"),
            new BigDecimal("101.50"),
            "TopUpNet",
            "BILLER_DECLINED",
            Instant.now());

    assertDoesNotThrow(() -> publisher.onAfterCommit(event));
  }
}
