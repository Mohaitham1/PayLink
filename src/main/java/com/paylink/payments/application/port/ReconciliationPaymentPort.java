package com.paylink.payments.application.port;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Public Payments contract exposing read queries and safe {@code Unknown}-payment resolution for
 * the Reconciliation module without leaking payment JPA entities.
 */
public interface ReconciliationPaymentPort {

  /** Returns payments belonging to {@code billerServiceIds} created in {@code [from, to)}. */
  List<PaymentSummary> findPaymentsByServicesAndWindow(
      Collection<UUID> billerServiceIds, Instant fromInclusive, Instant toExclusive);

  /**
   * Resolves an {@code Unknown} payment from a nightly settlement file. Implementations must remain
   * idempotent if the payment already reached a terminal status.
   */
  void resolveUnknownPayment(UUID paymentId, boolean paid, String reasonCode, String actor);

  /** Immutable payment projection used by Reconciliation. */
  record PaymentSummary(
      UUID paymentId,
      UUID billerServiceId,
      String reference,
      String billerReference,
      BigDecimal billAmount,
      BigDecimal feeAmount,
      BigDecimal totalAmount,
      String status,
      Instant createdAt) {}
}
