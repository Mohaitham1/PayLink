package com.paylink.fees.domain.strategy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Unit tests for fee Strategy pattern implementations. */
class FeeStrategyTest {

  @Test
  void fixedFeeAlwaysReturnsConfiguredAmount() {
    FeeStrategy strategy = new FixedFeeStrategy(Money.of(new BigDecimal("2.50")));

    assertEquals(
        new BigDecimal("2.50"), strategy.calculate(Money.of(new BigDecimal("100.00"))).amount());
    assertEquals(
        new BigDecimal("2.50"), strategy.calculate(Money.of(new BigDecimal("10.00"))).amount());
    assertEquals(
        new BigDecimal("2.50"), strategy.calculate(Money.of(new BigDecimal("0.00"))).amount());
  }

  @Test
  void percentageFeeUsesRateAndRespectsMinimum() {
    // 1.5% with minimum 1.00 EGP (mobile top-up rule)
    FeeStrategy strategy =
        new PercentageFeeStrategy(new BigDecimal("1.5"), Money.of(new BigDecimal("1.00")));

    // 100 * 1.5% = 1.50
    assertEquals(
        new BigDecimal("1.50"),
        strategy.calculate(Money.of(new BigDecimal("100.00"))).amount());

    // 50 * 1.5% = 0.75, raised to minimum 1.00
    assertEquals(
        new BigDecimal("1.00"),
        strategy.calculate(Money.of(new BigDecimal("50.00"))).amount());

    // 200 * 1.5% = 3.00
    assertEquals(
        new BigDecimal("3.00"),
        strategy.calculate(Money.of(new BigDecimal("200.00"))).amount());
  }

  @Test
  void tieredFeeUsesLowerTierAtOrBelowThreshold() {
    // Internet: 2 EGP up to 200, 4 EGP above
    FeeStrategy strategy =
        new TieredFeeStrategy(
            Money.of(new BigDecimal("200.00")),
            Money.of(new BigDecimal("2.00")),
            Money.of(new BigDecimal("4.00")));

    assertEquals(
        new BigDecimal("2.00"), strategy.calculate(Money.of(new BigDecimal("200.00"))).amount());
    assertEquals(
        new BigDecimal("2.00"), strategy.calculate(Money.of(new BigDecimal("50.00"))).amount());
    assertEquals(
        new BigDecimal("4.00"), strategy.calculate(Money.of(new BigDecimal("200.01"))).amount());
    assertEquals(
        new BigDecimal("4.00"), strategy.calculate(Money.of(new BigDecimal("500.00"))).amount());
  }

  @Test
  void percentageRejectsNegativeBillAmount() {
    FeeStrategy strategy =
        new PercentageFeeStrategy(new BigDecimal("1.5"), Money.of(new BigDecimal("1.00")));

    assertThrows(
        IllegalArgumentException.class,
        () -> strategy.calculate(Money.of(new BigDecimal("-10.00"))));
  }
}
