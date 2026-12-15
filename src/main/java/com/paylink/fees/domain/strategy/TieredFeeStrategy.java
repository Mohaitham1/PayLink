
package com.paylink.fees.domain.strategy;

import com.paylink.shared.util.Money;
import java.util.Objects;

/** Calculates a fee based on the bill amount threshold. */
public class TieredFeeStrategy implements FeeStrategy {

  private final Money thresholdAmount;
  private final Money lowerTierFee;
  private final Money upperTierFee;

  /**
   * Creates a tiered fee strategy.
   *
   * @param thresholdAmount the amount threshold for tier selection
   * @param lowerTierFee the fee at or below the threshold
   * @param upperTierFee the fee above the threshold
   */
  public TieredFeeStrategy(
      Money thresholdAmount, Money lowerTierFee, Money upperTierFee) {
    this.thresholdAmount =
        Objects.requireNonNull(thresholdAmount, "thresholdAmount must not be null");
    this.lowerTierFee =
        Objects.requireNonNull(lowerTierFee, "lowerTierFee must not be null");
    this.upperTierFee =
        Objects.requireNonNull(upperTierFee, "upperTierFee must not be null");
  }

  @Override
  public Money calculate(Money billAmount) {
    Objects.requireNonNull(billAmount, "billAmount must not be null");

    if (billAmount.amount().compareTo(thresholdAmount.amount()) <= 0) {
      return lowerTierFee;
    }

    return upperTierFee;
  }
}
