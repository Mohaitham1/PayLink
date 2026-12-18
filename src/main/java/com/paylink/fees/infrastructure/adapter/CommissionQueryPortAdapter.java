package com.paylink.fees.infrastructure.adapter;

import com.paylink.fees.application.port.CommissionQueryPort;
import com.paylink.fees.infrastructure.persistence.repository.CommissionJpaRepository;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Adapter implementing {@link CommissionQueryPort} on top of {@link CommissionJpaRepository}. */
@Component
public class CommissionQueryPortAdapter implements CommissionQueryPort {

  private final CommissionJpaRepository commissionRepository;

  /** Creates the adapter. */
  public CommissionQueryPortAdapter(CommissionJpaRepository commissionRepository) {
    this.commissionRepository =
        Objects.requireNonNull(commissionRepository, "commissionRepository must not be null");
  }

  @Override
  @Transactional(readOnly = true)
  public BigDecimal sumCreditedCommissionsForPayments(Collection<UUID> paymentIds) {
    if (paymentIds == null || paymentIds.isEmpty()) {
      return BigDecimal.ZERO.setScale(2);
    }
    BigDecimal sum = commissionRepository.sumCreditedAmountByPaymentIds(paymentIds);
    return sum == null ? BigDecimal.ZERO.setScale(2) : sum;
  }
}
