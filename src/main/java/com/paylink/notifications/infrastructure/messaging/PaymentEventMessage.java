package com.paylink.notifications.infrastructure.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Consumer-side DTO matching the versioned RabbitMQ payment event envelope defined in {@code
 * docs/team/EVENT_CONTRACTS.md}.
 */
public record PaymentEventMessage(
    UUID eventId,
    String eventType,
    Integer schemaVersion,
    Instant occurredAt,
    String aggregateType,
    String aggregateId,
    String correlationId,
    Payload payload) {

  /** Nested payment fields carried by {@link PaymentEventMessage}. */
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
