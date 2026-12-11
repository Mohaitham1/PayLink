package com.paylink.accounts.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.accounts.api.dto.AccountDtos.TopUpResponse;
import com.paylink.accounts.domain.model.Hold;
import com.paylink.accounts.domain.model.LedgerBucket;
import com.paylink.accounts.domain.model.Wallet;
import com.paylink.accounts.domain.model.WalletType;
import com.paylink.accounts.domain.repository.HoldRepository;
import com.paylink.accounts.domain.repository.WalletRepository;
import com.paylink.accounts.infrastructure.persistence.entity.LedgerEntryEntity;
import com.paylink.accounts.infrastructure.persistence.repository.LedgerJpaRepository;
import com.paylink.shared.audit.service.AuditLogService;
import com.paylink.shared.exception.DomainExceptions;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for WalletService (Person 1).
 * Covers top-up, hold/capture/release, and Hard Case 4 sequential form.
 */
@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

  @Mock private WalletRepository walletRepository;
  @Mock private LedgerJpaRepository ledgerJpaRepository;
  @Mock private HoldRepository holdRepository;
  @Mock private AuditLogService auditLogService;

  @InjectMocks private WalletService walletService;

  private UUID walletId;
  private UUID ownerId;
  private Wallet customerWallet;

  @BeforeEach
  void setUp() {
    walletId = UUID.randomUUID();
    ownerId = UUID.randomUUID();
    customerWallet = new Wallet(walletId, WalletType.CUSTOMER);
  }

  @Test
  void topUpWritesAvailableLedgerEntryAndReturnsBalances() {
    when(walletRepository.findById(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.isOwnedBy(walletId, ownerId, WalletType.CUSTOMER)).thenReturn(true);
    when(walletRepository.findCustomerVerificationLevelByWalletId(walletId))
        .thenReturn(Optional.of("BASIC"));
    when(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.AVAILABLE))
        .thenReturn(new BigDecimal("100.00"));
    when(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.HELD))
        .thenReturn(BigDecimal.ZERO);
    when(ledgerJpaRepository.save(any(LedgerEntryEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));

    TopUpResponse response =
        walletService.topUp(
            walletId, new BigDecimal("100.00"), ownerId + "|CUSTOMER", ownerId, "CUSTOMER");

    assertEquals(walletId, response.walletId());
    assertEquals(0, response.amount().compareTo(new BigDecimal("100.00")));

    ArgumentCaptor<LedgerEntryEntity> captor = ArgumentCaptor.forClass(LedgerEntryEntity.class);
    verify(ledgerJpaRepository).save(captor.capture());
    assertEquals("TOP_UP", captor.getValue().getEntryType());
    assertEquals("AVAILABLE", captor.getValue().getBucket());
    assertEquals(0, captor.getValue().getAmount().compareTo(new BigDecimal("100.00")));

    verify(auditLogService)
        .record(
            any(),
            eq("WALLET_TOP_UP"),
            eq("WALLET"),
            eq(walletId),
            any(),
            any(),
            any(),
            any());
  }

  @Test
  void topUpRejectsAmountBelowMinimum() {
    when(walletRepository.findById(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.isOwnedBy(walletId, ownerId, WalletType.CUSTOMER)).thenReturn(true);
    when(walletRepository.findCustomerVerificationLevelByWalletId(walletId))
        .thenReturn(Optional.of("BASIC"));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            walletService.topUp(
                walletId, new BigDecimal("1.00"), ownerId + "|CUSTOMER", ownerId, "CUSTOMER"));
  }

  @Test
  void placeHoldMovesFundsFromAvailableToHeld() {
    UUID paymentId = UUID.randomUUID();

    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.findCustomerVerificationLevelByWalletId(walletId))
        .thenReturn(Optional.of("VERIFIED"));
    when(holdRepository.findByPaymentId(paymentId))
        .thenReturn(Optional.empty());
    when(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.AVAILABLE))
        .thenReturn(new BigDecimal("500.00"));
    when(holdRepository.save(any(Hold.class))).thenAnswer(inv -> inv.getArgument(0));
    when(ledgerJpaRepository.save(any(LedgerEntryEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));

    Hold hold =
        walletService.placeHold(
            walletId, paymentId, new BigDecimal("100.00"), ownerId + "|CUSTOMER");

    assertEquals("ACTIVE", hold.status());
    assertEquals(0, hold.amount().compareTo(new BigDecimal("100.00")));
    assertEquals(paymentId, hold.paymentId());
    verify(ledgerJpaRepository, org.mockito.Mockito.times(2)).save(any(LedgerEntryEntity.class));
  }

  @Test
  void placeHoldRejectsWhenInsufficientAvailableBalance() {
    UUID paymentId = UUID.randomUUID();

    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.findCustomerVerificationLevelByWalletId(walletId))
        .thenReturn(Optional.of("VERIFIED"));
    when(holdRepository.findByPaymentId(paymentId))
        .thenReturn(Optional.empty());
    when(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.AVAILABLE))
        .thenReturn(new BigDecimal("50.00"));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            walletService.placeHold(
                walletId, paymentId, new BigDecimal("100.00"), ownerId + "|CUSTOMER"));

    verify(holdRepository, never()).save(any());
    verify(ledgerJpaRepository, never()).save(any());
  }

  @Test
  void captureHoldMarksHoldCaptured() {
    UUID paymentId = UUID.randomUUID();
    UUID holdId = UUID.randomUUID();
    Hold active =
        new Hold(
            holdId,
            walletId,
            paymentId,
            new BigDecimal("80.00"),
            "ACTIVE",
            Instant.now(),
            Instant.now());

    when(holdRepository.findByPaymentId(paymentId)).thenReturn(Optional.of(active));
    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));
    when(holdRepository.save(any(Hold.class))).thenAnswer(inv -> inv.getArgument(0));
    when(ledgerJpaRepository.save(any(LedgerEntryEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));

    Hold captured = walletService.captureHold(paymentId, ownerId + "|CUSTOMER");
    assertEquals("CAPTURED", captured.status());
    verify(ledgerJpaRepository, atLeastOnce()).save(any(LedgerEntryEntity.class));
  }

  @Test
  void releaseHoldRestoresAvailableBalance() {
    UUID paymentId = UUID.randomUUID();
    UUID holdId = UUID.randomUUID();
    Hold active =
        new Hold(
            holdId,
            walletId,
            paymentId,
            new BigDecimal("80.00"),
            "ACTIVE",
            Instant.now(),
            Instant.now());

    when(holdRepository.findByPaymentId(paymentId)).thenReturn(Optional.of(active));
    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));
    when(holdRepository.save(any(Hold.class))).thenAnswer(inv -> inv.getArgument(0));
    when(ledgerJpaRepository.save(any(LedgerEntryEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));

    Hold released = walletService.releaseHold(paymentId, ownerId + "|CUSTOMER");
    assertEquals("RELEASED", released.status());
    verify(ledgerJpaRepository, org.mockito.Mockito.times(2)).save(any(LedgerEntryEntity.class));
  }

  /**
   * Hard Case 4 (core rule): balance covers only one hold.
   * First hold succeeds, second is rejected; available never goes negative.
   */
  @Test
  void hardCase4_onlyOneHoldSucceedsWhenBalanceCoversOne() {
    UUID payment1 = UUID.randomUUID();
    AtomicReference<BigDecimal> available = new AtomicReference<>(new BigDecimal("100.00"));

    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.findCustomerVerificationLevelByWalletId(walletId))
        .thenReturn(Optional.of("VERIFIED"));
    when(holdRepository.findByPaymentId(any())).thenReturn(Optional.empty());
    when(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.AVAILABLE))
        .thenAnswer(inv -> available.get());
    when(holdRepository.save(any(Hold.class)))
        .thenAnswer(
            inv -> {
              Hold h = inv.getArgument(0);
              available.updateAndGet(a -> a.subtract(h.amount()));
              return h;
            });
    when(ledgerJpaRepository.save(any(LedgerEntryEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));

    Hold first =
        walletService.placeHold(
            walletId, payment1, new BigDecimal("100.00"), ownerId + "|CUSTOMER");
    assertEquals("ACTIVE", first.status());

    UUID payment2 = UUID.randomUUID();
    DomainExceptions.BadRequestException second =
        assertThrows(
            DomainExceptions.BadRequestException.class,
            () ->
                walletService.placeHold(
                    walletId, payment2, new BigDecimal("100.00"), ownerId + "|CUSTOMER"));

    assertTrue(second.getMessage().toLowerCase().contains("insufficient"));
    assertTrue(available.get().compareTo(BigDecimal.ZERO) >= 0);
    assertEquals(0, available.get().compareTo(BigDecimal.ZERO));
  }
}
