package com.paylink.payments.infrastructure.query;

import com.paylink.payments.application.port.PaymentFraudQueryPort;
import com.paylink.payments.infrastructure.persistence.entity.PaymentEntity;
import com.paylink.payments.infrastructure.persistence.repository.PaymentJpaRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Defines PaymentFraudQueryAdapter for the PayLink module.
 */
@Component
public class PaymentFraudQueryAdapter implements PaymentFraudQueryPort {
  private static final List<String> DAILY_LIMIT_STATUSES =
      List.of("FUNDSHELD", "SENTTOBILLER", "UNKNOWN", "COMPLETED");

  private final PaymentJpaRepository payments;

  public PaymentFraudQueryAdapter(PaymentJpaRepository payments) {
    this.payments = payments;
  }

  @Override
  public BigDecimal sumBillAmountSince(String accountType, UUID accountId, Instant since) {
    List<PaymentEntity> records = findPayments(accountType, accountId, since);
    return records.stream()
        .filter(payment -> countsTowardDailyLimit(payment.getStatus()))
        .map(PaymentEntity::getBillAmount)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  @Override
  public long countPaymentRequestsSince(String accountType, UUID accountId, Instant since) {
    return accountType.equals("AGENT")
        ? payments.countByAgentIdAndCreatedAtGreaterThanEqual(accountId, since)
        : payments.countByCustomerIdAndCreatedAtGreaterThanEqual(accountId, since);
  }

  private List<PaymentEntity> findPayments(String accountType, UUID accountId, Instant since) {
    return accountType.equals("AGENT")
        ? payments.findByAgentIdAndCreatedAtGreaterThanEqual(accountId, since)
        : payments.findByCustomerIdAndCreatedAtGreaterThanEqual(accountId, since);
  }

  private boolean countsTowardDailyLimit(String status) {
    return DAILY_LIMIT_STATUSES.contains(status.replace("_", "").toUpperCase());
  }
}
