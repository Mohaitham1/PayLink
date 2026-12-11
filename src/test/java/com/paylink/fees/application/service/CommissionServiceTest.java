package com.paylink.fees.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.accounts.application.service.WalletService;
import com.paylink.fees.domain.model.Commission;
import com.paylink.fees.domain.repository.CommissionRepository;
import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for commission calculation and wallet crediting. */
@ExtendWith(MockitoExtension.class)
class CommissionServiceTest {

  @Mock private CommissionRepository commissionRepository;
  @Mock private WalletService walletService;

  @InjectMocks private CommissionService commissionService;

  @Test
  void creditsFortyPercentOfFeeToAgentWallet() {
    UUID paymentId = UUID.randomUUID();
    UUID agentId = UUID.randomUUID();
    when(commissionRepository.existsByPaymentId(paymentId)).thenReturn(false);

    Money result =
        commissionService.creditCommission(
            paymentId, agentId, Money.of(new BigDecimal("10.00")));

    assertEquals(0, result.amount().compareTo(new BigDecimal("4.00")));
    ArgumentCaptor<Commission> captor = ArgumentCaptor.forClass(Commission.class);
    verify(commissionRepository).save(captor.capture());
    assertEquals(paymentId, captor.getValue().paymentId());
    assertEquals(agentId, captor.getValue().agentId());
    assertEquals(0, captor.getValue().amount().compareTo(new BigDecimal("4.00")));
    assertEquals("CREDITED", captor.getValue().status());
    verify(walletService).creditCommission(agentId, paymentId, new BigDecimal("4.00"));
  }

  @Test
  void roundsCommissionToTwoDecimalPlaces() {
    UUID paymentId = UUID.randomUUID();
    UUID agentId = UUID.randomUUID();
    when(commissionRepository.existsByPaymentId(paymentId)).thenReturn(false);

    Money result =
        commissionService.creditCommission(
            paymentId, agentId, Money.of(new BigDecimal("1.13")));

    assertEquals(0, result.amount().compareTo(new BigDecimal("0.45")));
    verify(walletService).creditCommission(agentId, paymentId, new BigDecimal("0.45"));
  }

  @Test
  void zeroFeeDoesNotCreateCommissionOrCreditWallet() {
    Money result =
        commissionService.creditCommission(
            UUID.randomUUID(), UUID.randomUUID(), Money.of(BigDecimal.ZERO));

    assertEquals(BigDecimal.ZERO.setScale(2), result.amount());
    verify(commissionRepository, never()).existsByPaymentId(any());
    verify(commissionRepository, never()).save(any());
    verify(walletService, never()).creditCommission(any(), any(), any());
  }

  @Test
  void rejectsDuplicateCommissionForPayment() {
    UUID paymentId = UUID.randomUUID();
    when(commissionRepository.existsByPaymentId(paymentId)).thenReturn(true);

    assertThrows(
        IllegalStateException.class,
        () ->
            commissionService.creditCommission(
                paymentId, UUID.randomUUID(), Money.of(new BigDecimal("10.00"))));

    verify(commissionRepository, never()).save(any());
    verify(walletService, never()).creditCommission(any(), any(), any());
  }

  @Test
  void rejectsNegativeFee() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            commissionService.creditCommission(
                UUID.randomUUID(), UUID.randomUUID(), Money.of(new BigDecimal("-1.00"))));
  }

  @Test
  void rejectsNullParameters() {
    UUID paymentId = UUID.randomUUID();
    UUID agentId = UUID.randomUUID();
    Money fee = Money.of(new BigDecimal("1.00"));

    assertThrows(
        IllegalArgumentException.class,
        () -> commissionService.creditCommission(null, agentId, fee));
    assertThrows(
        IllegalArgumentException.class,
        () -> commissionService.creditCommission(paymentId, null, fee));
    assertThrows(
        IllegalArgumentException.class,
        () -> commissionService.creditCommission(paymentId, agentId, null));
  }
}
