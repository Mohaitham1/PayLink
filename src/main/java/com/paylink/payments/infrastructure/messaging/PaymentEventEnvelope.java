package com.paylink.payments.infrastructure.messaging;

import com.paylink.payments.application.event.PaymentOutcomeEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Versioned RabbitMQ event envelope matching {@code docs/team/EVENT_CONTRACTS.md}.
 *
 * @param eventId unique event identifier for consumer deduplication
 * @param eventType stable routing event type ({@code payment.completed.v1} / {@code
 *     payment.failed.v1})
 * @param schemaVersion schema version number
 * @param occurredAt UTC event timestamp
 * @param aggregateType source aggregate type ({@code PAYMENT})
 * @param aggregateId payment identifier as string
 * @param correlationId correlation identifier (payment identifier as string)
 * @param payload event payload fields needed by consumers
 */
public record PaymentEventEnvelope(
    UUID eventId,
    String eventType,
    int schemaVersion,
    Instant occurredAt,
    String aggregateType,
    String aggregateId,
    String correlationId,
    Payload payload) {

  /** Converts an internal {@link PaymentOutcomeEvent} into the external RabbitMQ envelope. */
  public static PaymentEventEnvelope from(PaymentOutcomeEvent event) {
    String id = event.paymentId().toString();
    return new PaymentEventEnvelope(
        event.eventId(),
        event.eventType(),
        event.schemaVersion(),
        event.occurredAt(),
        "PAYMENT",
        id,
        id,
        new Payload(
            event.paymentId(),
            event.customerId(),
            event.agentId(),
            event.paymentReference(),
            event.paymentStatus(),
            event.billAmount(),
            event.feeAmount(),
            event.totalAmount(),
            event.billerName(),
            event.failureReason()));
  }

  /** Payment event payload published on {@code paylink.events}. */
  public record Payload(
      UUID paymentId,
      UUID customerId,
      UUID agentId,
      String paymentReference,
      String paymentStatus,
      BigDecimal billAmount,
      BigDecimal feeAmount,
      BigDecimal totalAmount,
      String billerName,
      String failureReason) {}
}
