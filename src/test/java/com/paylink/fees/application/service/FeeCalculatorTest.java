package com.paylink.fees.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.paylink.fees.domain.model.FeeConfig;
import com.paylink.fees.domain.model.FeeStrategyType;
import com.paylink.fees.domain.repository.FeeConfigRepository;
import com.paylink.fees.domain.repository.PromotionRepository;
import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for FeeCalculator including promotion zero-fee rule. */
@ExtendWith(MockitoExtension.class)
class FeeCalculatorTest {

  @Mock private FeeConfigRepository feeConfigRepository;
  @Mock private PromotionRepository promotionRepository;

  @InjectMocks private FeeCalculator feeCalculator;

  @Test
  void calculateFeeUsesFixedStrategy() {
    UUID serviceId = UUID.randomUUID();
    UUID billerId = UUID.randomUUID();

    FeeConfig config =
        new FeeConfig(
            UUID.randomUUID(),
            serviceId,
            FeeStrategyType.FIXED,
            Money.of(new BigDecimal("2.50")),
            null,
            null,
            null,
            null,
            null,
            true);

    when(feeConfigRepository.findActiveByBillerServiceId(serviceId))
        .thenReturn(Optional.of(config));
    when(feeConfigRepository.findBillerIdByBillerServiceId(serviceId))
        .thenReturn(Optional.of(billerId));
    when(promotionRepository.hasActivePromotion(eq(billerId), any(LocalDate.class)))
        .thenReturn(false);

    Money fee = feeCalculator.calculateFee(serviceId, Money.of(new BigDecimal("350.00")));
    assertEquals(new BigDecimal("2.50"), fee.amount());
  }

  @Test
  void activePromotionForcesZeroFee() {
    UUID serviceId = UUID.randomUUID();
    UUID billerId = UUID.randomUUID();

    FeeConfig config =
        new FeeConfig(
            UUID.randomUUID(),
            serviceId,
            FeeStrategyType.FIXED,
            Money.of(new BigDecimal("2.50")),
            null,
            null,
            null,
            null,
            null,
            true);

    when(feeConfigRepository.findActiveByBillerServiceId(serviceId))
        .thenReturn(Optional.of(config));
    when(feeConfigRepository.findBillerIdByBillerServiceId(serviceId))
        .thenReturn(Optional.of(billerId));
    when(promotionRepository.hasActivePromotion(eq(billerId), any(LocalDate.class)))
        .thenReturn(true);

    Money fee = feeCalculator.calculateFee(serviceId, Money.of(new BigDecimal("350.00")));
    assertEquals(0, fee.amount().compareTo(BigDecimal.ZERO));
  }

  @Test
  void calculateFeeUsesPercentageStrategy() {
    UUID serviceId = UUID.randomUUID();
    UUID billerId = UUID.randomUUID();

    FeeConfig config =
        new FeeConfig(
            UUID.randomUUID(),
            serviceId,
            FeeStrategyType.PERCENTAGE,
            null,
            new BigDecimal("1.5"),
            Money.of(new BigDecimal("1.00")),
            null,
            null,
            null,
            true);

    when(feeConfigRepository.findActiveByBillerServiceId(serviceId))
        .thenReturn(Optional.of(config));
    when(feeConfigRepository.findBillerIdByBillerServiceId(serviceId))
        .thenReturn(Optional.of(billerId));
    when(promotionRepository.hasActivePromotion(eq(billerId), any(LocalDate.class)))
        .thenReturn(false);

    Money fee = feeCalculator.calculateFee(serviceId, Money.of(new BigDecimal("100.00")));
    assertEquals(new BigDecimal("1.50"), fee.amount());
    assertEquals(
        new BigDecimal("1.00"),
        feeCalculator.calculateFee(serviceId, Money.of(new BigDecimal("20.00"))).amount());
    assertEquals(
        new BigDecimal("3.76"),
        feeCalculator.calculateFee(serviceId, Money.of(new BigDecimal("250.50"))).amount());
  }

  @Test
  void calculateFeeUsesTieredStrategyBoundaries() {
    UUID serviceId = UUID.randomUUID();
    UUID billerId = UUID.randomUUID();

    FeeConfig config =
        new FeeConfig(
            UUID.randomUUID(),
            serviceId,
            FeeStrategyType.TIERED,
            null,
            null,
            null,
            Money.of(new BigDecimal("200.00")),
            Money.of(new BigDecimal("2.00")),
            Money.of(new BigDecimal("4.00")),
            true);

    when(feeConfigRepository.findActiveByBillerServiceId(serviceId))
        .thenReturn(Optional.of(config));
    when(feeConfigRepository.findBillerIdByBillerServiceId(serviceId))
        .thenReturn(Optional.of(billerId));
    when(promotionRepository.hasActivePromotion(eq(billerId), any(LocalDate.class)))
        .thenReturn(false);

    assertEquals(
        new BigDecimal("2.00"),
        feeCalculator.calculateFee(serviceId, Money.of(new BigDecimal("200.00"))).amount());
    assertEquals(
        new BigDecimal("4.00"),
        feeCalculator.calculateFee(serviceId, Money.of(new BigDecimal("200.01"))).amount());
  }

  @Test
  void missingFeeConfigThrows() {
    UUID serviceId = UUID.randomUUID();
    when(feeConfigRepository.findActiveByBillerServiceId(serviceId)).thenReturn(Optional.empty());

    assertThrows(
        IllegalStateException.class,
        () -> feeCalculator.calculateFee(serviceId, Money.of(new BigDecimal("10.00"))));
  }
}
