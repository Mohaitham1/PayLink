package com.paylink.payments.infrastructure.query;

import com.paylink.payments.application.PaymentTransactionService;
import com.paylink.payments.application.port.ReconciliationPaymentPort;
import com.paylink.payments.infrastructure.persistence.entity.PaymentEntity;
import com.paylink.payments.infrastructure.persistence.repository.PaymentJpaRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Implements {@link ReconciliationPaymentPort} for the Reconciliation module. */
@Component
public class ReconciliationPaymentAdapter implements ReconciliationPaymentPort {

  private final PaymentJpaRepository payments;
  private final PaymentTransactionService transactionService;

  /** Creates the adapter. */
  public ReconciliationPaymentAdapter(
      PaymentJpaRepository payments, PaymentTransactionService transactionService) {
    this.payments = Objects.requireNonNull(payments, "payments must not be null");
    this.transactionService =
        Objects.requireNonNull(transactionService, "transactionService must not be null");
  }

  @Override
  @Transactional(readOnly = true)
  public List<PaymentSummary> findPaymentsByServicesAndWindow(
      Collection<UUID> billerServiceIds, Instant fromInclusive, Instant toExclusive) {
    Objects.requireNonNull(fromInclusive, "fromInclusive must not be null");
    Objects.requireNonNull(toExclusive, "toExclusive must not be null");
    if (billerServiceIds == null || billerServiceIds.isEmpty()) {
      return List.of();
    }
    return payments
        .findByBillerServiceIdInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            billerServiceIds, fromInclusive, toExclusive)
        .stream()
        .map(ReconciliationPaymentAdapter::toSummary)
        .toList();
  }

  @Override
  public void resolveUnknownPayment(
      UUID paymentId, boolean paid, String reasonCode, String actor) {
    transactionService.resolveUnknownFromReconciliation(paymentId, paid, reasonCode, actor);
  }

  private static PaymentSummary toSummary(PaymentEntity entity) {
    return new PaymentSummary(
        entity.getId(),
        entity.getBillerServiceId(),
        entity.getReference(),
        entity.getBillerReference(),
        entity.getBillAmount(),
        entity.getFeeAmount(),
        entity.getTotalAmount(),
        entity.getStatus(),
        entity.getCreatedAt());
  }
}
