package com.paylink.payments.application.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Internal application event emitted inside a committed payment transaction when a payment reaches
 * a terminal completion or failure outcome.
 *
 * @param eventId unique event identifier used for consumer deduplication
 * @param eventType stable versioned event name ({@code payment.completed.v1} or {@code
 *     payment.failed.v1})
 * @param schemaVersion contract schema version (starts at 1)
 * @param occurredAt UTC timestamp when the outcome occurred
 * @param paymentId payment identifier
 * @param customerId owning customer identifier (nullable for agent-initiated payments)
 * @param agentId owning agent identifier (nullable for customer-initiated payments)
 * @param paymentReference PayLink payment reference
 * @param paymentStatus payment status ({@code Completed} or {@code Failed})
 * @param billAmount bill principal amount
 * @param feeAmount fee amount
 * @param totalAmount total debited amount ({@code billAmount + feeAmount})
 * @param billerName biller display name when available
 * @param failureReason failure reason code when {@code paymentStatus} is {@code Failed}
 */
public record PaymentOutcomeEvent(
    UUID eventId,
    String eventType,
    int schemaVersion,
    Instant occurredAt,
    UUID paymentId,
    UUID customerId,
    UUID agentId,
    String paymentReference,
    String paymentStatus,
    BigDecimal billAmount,
    BigDecimal feeAmount,
    BigDecimal totalAmount,
    String billerName,
    String failureReason) {

  public static final String TYPE_COMPLETED = "payment.completed.v1";
  public static final String TYPE_FAILED = "payment.failed.v1";
  public static final int CURRENT_SCHEMA_VERSION = 1;

  /** Validates required event fields. */
  public PaymentOutcomeEvent {
    Objects.requireNonNull(eventId, "eventId must not be null");
    Objects.requireNonNull(eventType, "eventType must not be null");
    Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    Objects.requireNonNull(paymentId, "paymentId must not be null");
    Objects.requireNonNull(paymentReference, "paymentReference must not be null");
    Objects.requireNonNull(paymentStatus, "paymentStatus must not be null");
    Objects.requireNonNull(billAmount, "billAmount must not be null");
    Objects.requireNonNull(feeAmount, "feeAmount must not be null");
    Objects.requireNonNull(totalAmount, "totalAmount must not be null");
  }

  /** Creates a {@code payment.completed.v1} event. */
  public static PaymentOutcomeEvent completed(
      UUID paymentId,
      UUID customerId,
      UUID agentId,
      String paymentReference,
      BigDecimal billAmount,
      BigDecimal feeAmount,
      BigDecimal totalAmount,
      String billerName,
      Instant occurredAt) {
    return new PaymentOutcomeEvent(
        UUID.randomUUID(),
        TYPE_COMPLETED,
        CURRENT_SCHEMA_VERSION,
        occurredAt,
        paymentId,
        customerId,
        agentId,
        paymentReference,
        "Completed",
        billAmount,
        feeAmount,
        totalAmount,
        billerName,
        null);
  }

  /** Creates a {@code payment.failed.v1} event. */
  public static PaymentOutcomeEvent failed(
      UUID paymentId,
      UUID customerId,
      UUID agentId,
      String paymentReference,
      BigDecimal billAmount,
      BigDecimal feeAmount,
      BigDecimal totalAmount,
      String billerName,
      String failureReason,
      Instant occurredAt) {
    return new PaymentOutcomeEvent(
        UUID.randomUUID(),
        TYPE_FAILED,
        CURRENT_SCHEMA_VERSION,
        occurredAt,
        paymentId,
        customerId,
        agentId,
        paymentReference,
        "Failed",
        billAmount,
        feeAmount,
        totalAmount,
        billerName,
        failureReason);
  }
}
