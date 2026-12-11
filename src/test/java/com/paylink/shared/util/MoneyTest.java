package com.paylink.shared.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Unit tests for the Money value object. */
class MoneyTest {

  @Test
  void normalizesWholeAmountsToTwoDecimalPlaces() {
    assertEquals(new BigDecimal("10.00"), Money.of(new BigDecimal("10")).amount());
  }

  @Test
  void addsAmountsWithoutLosingPrecision() {
    Money result =
        Money.of(new BigDecimal("10.25")).add(Money.of(new BigDecimal("0.75")));

    assertEquals(new BigDecimal("11.00"), result.amount());
  }

  @Test
  void rejectsAmountsWithMoreThanTwoNonZeroDecimalPlaces() {
    assertThrows(
        ArithmeticException.class,
        () -> Money.of(new BigDecimal("1.001")));
  }

  @Test
  void reportsWhetherAmountIsPositive() {
    assertEquals(true, Money.of(new BigDecimal("0.01")).isPositive());
    assertEquals(false, Money.of(BigDecimal.ZERO).isPositive());
  }
}
