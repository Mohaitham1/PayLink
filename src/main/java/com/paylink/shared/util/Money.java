package com.paylink.shared.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Value object representing a monetary amount with two decimal places. */
public record Money(BigDecimal amount) {

  public Money {
    Objects.requireNonNull(amount, "amount must not be null");
    amount = amount.setScale(2, RoundingMode.UNNECESSARY);
  }

  public static Money of(BigDecimal amount) {
    return new Money(amount);
  }

  public Money add(Money other) {
    return new Money(amount.add(other.amount));
  }

  public boolean isPositive() {
    return amount.compareTo(BigDecimal.ZERO) > 0;
  }
}
