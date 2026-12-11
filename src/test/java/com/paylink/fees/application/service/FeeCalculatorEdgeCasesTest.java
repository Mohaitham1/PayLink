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

/** Boundary tests for fee calculation. */
@ExtendWith(MockitoExtension.class)
class FeeCalculatorEdgeCasesTest {

  @Mock private FeeConfigRepository feeConfigRepository;
  @Mock private PromotionRepository promotionRepository;

  @InjectMocks private FeeCalculator feeCalculator;

  @Test
  void calculateFeeUsesTieredStrategy() {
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

    Money fee = feeCalculator.calculateFee(serviceId, Money.of(new BigDecimal("250.00")));

    assertEquals(new BigDecimal("4.00"), fee.amount());
  }

  @Test
  void rejectsNullServiceId() {
    assertThrows(
        IllegalArgumentException.class,
        () -> feeCalculator.calculateFee(null, Money.of(new BigDecimal("10.00"))));
  }

  @Test
  void rejectsNullBillAmount() {
    assertThrows(
        IllegalArgumentException.class,
        () -> feeCalculator.calculateFee(UUID.randomUUID(), null));
  }

  @Test
  void rejectsNegativeBillAmountBeforeRepositoryLookup() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            feeCalculator.calculateFee(
                UUID.randomUUID(), Money.of(new BigDecimal("-0.01"))));
  }

  @Test
  void missingBillerForServiceThrows() {
    UUID serviceId = UUID.randomUUID();
    FeeConfig config =
        new FeeConfig(
            UUID.randomUUID(),
            serviceId,
            FeeStrategyType.FIXED,
            Money.of(new BigDecimal("2.00")),
            null,
            null,
            null,
            null,
            null,
            true);
    when(feeConfigRepository.findActiveByBillerServiceId(serviceId))
        .thenReturn(Optional.of(config));
    when(feeConfigRepository.findBillerIdByBillerServiceId(serviceId))
        .thenReturn(Optional.empty());

    assertThrows(
        IllegalStateException.class,
        () ->
            feeCalculator.calculateFee(
                serviceId, Money.of(new BigDecimal("100.00"))));
  }
}
