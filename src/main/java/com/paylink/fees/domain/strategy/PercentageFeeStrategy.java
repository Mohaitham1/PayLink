
package com.paylink.fees.domain.strategy;

import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Calculates a percentage-based fee with an optional minimum fee. */
public class PercentageFeeStrategy implements FeeStrategy {

  private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

  private final BigDecimal percentageRate;
  private final Money minimumFee;

  /**
   * Creates a percentage fee strategy.
   *
   * @param percentageRate the percentage rate to apply
   * @param minimumFee the minimum fee amount
   */
  public PercentageFeeStrategy(BigDecimal percentageRate, Money minimumFee) {
    this.percentageRate =
        Objects.requireNonNull(percentageRate, "percentageRate must not be null");
    this.minimumFee = Objects.requireNonNull(minimumFee, "minimumFee must not be null");

    if (percentageRate.signum() < 0 || minimumFee.amount().signum() < 0) {
      throw new IllegalArgumentException("Fee configuration must not be negative");
    }
  }

  @Override
  public Money calculate(Money billAmount) {
    Objects.requireNonNull(billAmount, "billAmount must not be null");

    if (billAmount.amount().signum() < 0) {
      throw new IllegalArgumentException("Bill amount must not be negative");
    }

    BigDecimal calculatedFee =
        billAmount.amount()
            .multiply(percentageRate)
            .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);

    return Money.of(calculatedFee.max(minimumFee.amount()));
  }
}
