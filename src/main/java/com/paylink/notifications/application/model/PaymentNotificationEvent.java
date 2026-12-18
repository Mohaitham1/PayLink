package com.paylink.notifications.application.model;

import com.paylink.notifications.domain.model.NotificationType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.UUID;

/**
 * Normalized internal application event representing a payment outcome that requires customer
 * notification. Independent of any external broker or upstream module DTOs.
 *
 * @param eventId unique event identifier used for deduplication
 * @param paymentId payment identifier
 * @param customerId customer identifier (may be null for agent walk-in payments)
 * @param paymentReference human-readable payment reference
 * @param type notification type ({@code PAYMENT_COMPLETED} or {@code PAYMENT_FAILED})
 * @param amount monetary amount associated with the payment
 * @param billerName optional biller display name
 * @param failureReason optional failure reason code or description for failed payments
 */
public record PaymentNotificationEvent(
    UUID eventId,
    UUID paymentId,
    UUID customerId,
    String paymentReference,
    NotificationType type,
    BigDecimal amount,
    String billerName,
    String failureReason) {

  /** Validates required event fields and normalizes optional text and money scale. */
  public PaymentNotificationEvent {
    Objects.requireNonNull(eventId, "eventId must not be null");
    Objects.requireNonNull(paymentId, "paymentId must not be null");
    if (paymentReference == null || paymentReference.isBlank()) {
      throw new IllegalArgumentException("paymentReference must not be blank");
    }
    paymentReference = paymentReference.trim();
    Objects.requireNonNull(type, "type must not be null");
    Objects.requireNonNull(amount, "amount must not be null");
    if (amount.signum() <= 0) {
      throw new IllegalArgumentException("amount must be positive");
    }
    amount = amount.setScale(2, RoundingMode.HALF_UP);
    billerName = normalizeOptional(billerName);
    failureReason = normalizeOptional(failureReason);
  }

  private static String normalizeOptional(String value) {
    return (value == null || value.isBlank()) ? null : value.trim();
  }
}
