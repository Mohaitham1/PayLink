package com.paylink.fees.application.service;

import com.paylink.accounts.application.service.WalletService;
import com.paylink.fees.domain.model.Commission;
import com.paylink.fees.domain.repository.CommissionRepository;
import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Application service for calculating and crediting agent commissions. */
@Service
public class CommissionService {

  private static final BigDecimal COMMISSION_RATE = new BigDecimal("0.40");

  private final CommissionRepository commissionRepository;
  private final WalletService walletService;

  public CommissionService(
      CommissionRepository commissionRepository, WalletService walletService) {
    this.commissionRepository = commissionRepository;
    this.walletService = walletService;
  }

  /**
   * Calculates and credits an agent commission for a payment.
   *
   * @param paymentId the payment identifier
   * @param agentId the agent identifier
   * @param feeAmount the fee amount used as commission base
   * @return the credited commission amount
   */
  @Transactional
  public Money creditCommission(UUID paymentId, UUID agentId, Money feeAmount) {
    if (paymentId == null || agentId == null || feeAmount == null) {
      throw new IllegalArgumentException("Commission parameters must not be null");
    }

    if (feeAmount.amount().signum() < 0) {
      throw new IllegalArgumentException("Fee amount must not be negative");
    }

    BigDecimal commissionAmount =
        feeAmount.amount()
            .multiply(COMMISSION_RATE)
            .setScale(2, RoundingMode.HALF_UP);

    Money commission = Money.of(commissionAmount);

    if (!commission.isPositive()) {
      return commission;
    }

    if (commissionRepository.existsByPaymentId(paymentId)) {
      throw new IllegalStateException("Commission already recorded for this payment");
    }

    Commission record =
        new Commission(
            UUID.randomUUID(),
            paymentId,
            agentId,
            commission.amount(),
            "CREDITED",
            Instant.now());

    commissionRepository.save(record);

    walletService.creditCommission(agentId, paymentId, commission.amount());

    return commission;
  }
}