
package com.paylink.fees.application.service;

import com.paylink.fees.domain.model.FeeConfig;
import com.paylink.fees.domain.repository.FeeConfigRepository;
import com.paylink.fees.domain.repository.PromotionRepository;
import com.paylink.fees.domain.strategy.FeeStrategy;
import com.paylink.fees.domain.strategy.FixedFeeStrategy;
import com.paylink.fees.domain.strategy.PercentageFeeStrategy;
import com.paylink.fees.domain.strategy.TieredFeeStrategy;
import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Calculates fees using the configured fee strategy and active promotions. */
@Service
public class FeeCalculator {

  private static final ZoneId EGYPT_ZONE = ZoneId.of("Africa/Cairo");

  private final FeeConfigRepository feeConfigRepository;
  private final PromotionRepository promotionRepository;

  public FeeCalculator(
      FeeConfigRepository feeConfigRepository,
      PromotionRepository promotionRepository) {
    this.feeConfigRepository = feeConfigRepository;
    this.promotionRepository = promotionRepository;
  }

  /**
   * Calculates the fee for a biller service and bill amount.
   *
   * @param billerServiceId the biller service identifier
   * @param billAmount the bill amount
   * @return the calculated fee
   */
  public Money calculateFee(UUID billerServiceId, Money billAmount) {
    if (billerServiceId == null || billAmount == null) {
      throw new IllegalArgumentException("Biller service and bill amount must not be null");
    }

    if (billAmount.amount().signum() < 0) {
      throw new IllegalArgumentException("Bill amount must not be negative");
    }

    FeeConfig config =
        feeConfigRepository
            .findActiveByBillerServiceId(billerServiceId)
            .orElseThrow(() -> new IllegalStateException("Active fee configuration not found"));

    UUID billerId =
        feeConfigRepository
            .findBillerIdByBillerServiceId(billerServiceId)
            .orElseThrow(() -> new IllegalStateException("Biller service not found"));

    LocalDate today = LocalDate.now(EGYPT_ZONE);

    if (promotionRepository.hasActivePromotion(billerId, today)) {
      return Money.of(BigDecimal.ZERO);
    }

    return createStrategy(config).calculate(billAmount);
  }

  private FeeStrategy createStrategy(FeeConfig config) {
    return switch (config.strategyType()) {
      case FIXED -> new FixedFeeStrategy(config.fixedAmount());
      case PERCENTAGE ->
          new PercentageFeeStrategy(config.percentageRate(), config.minimumFee());
      case TIERED ->
          new TieredFeeStrategy(
              config.thresholdAmount(),
              config.lowerTierFee(),
              config.upperTierFee());
    };
  }
}
