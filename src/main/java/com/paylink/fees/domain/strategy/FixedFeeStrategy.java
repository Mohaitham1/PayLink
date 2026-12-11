
package com.paylink.fees.domain.strategy;

import com.paylink.shared.util.Money;
import java.util.Objects;

/** Calculates a fixed fee regardless of the bill amount. */
public class FixedFeeStrategy implements FeeStrategy {

  private final Money fixedFee;

  public FixedFeeStrategy(Money fixedFee) {
    this.fixedFee = Objects.requireNonNull(fixedFee, "fixedFee must not be null");
  }

  @Override
  public Money calculate(Money billAmount) {
    Objects.requireNonNull(billAmount, "billAmount must not be null");
    return fixedFee;
  }
}
