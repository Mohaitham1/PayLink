
package com.paylink.accounts.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.accounts.api.dto.AccountDtos.LedgerEntryResponse;
import com.paylink.accounts.domain.model.Hold;
import com.paylink.accounts.domain.model.LedgerBucket;
import com.paylink.accounts.domain.model.Wallet;
import com.paylink.accounts.domain.model.WalletBalance;
import com.paylink.accounts.domain.model.WalletType;
import com.paylink.accounts.domain.repository.HoldRepository;
import com.paylink.accounts.domain.repository.WalletRepository;
import com.paylink.accounts.infrastructure.persistence.entity.LedgerEntryEntity;
import com.paylink.accounts.infrastructure.persistence.repository.LedgerJpaRepository;
import com.paylink.shared.audit.service.AuditLogService;
import com.paylink.shared.exception.DomainExceptions;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Additional boundary and authorization tests for wallet use cases. */
@ExtendWith(MockitoExtension.class)
class WalletServiceEdgeCasesTest {

  @Mock private WalletRepository walletRepository;
  @Mock private HoldRepository holdRepository;
  @Mock private LedgerJpaRepository ledgerJpaRepository;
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
  void balanceIsCalculatedFromAvailableAndHeldLedgerBuckets() {
    when(walletRepository.findById(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.isOwnedBy(walletId, ownerId, WalletType.CUSTOMER)).thenReturn(true);
    when(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.AVAILABLE))
        .thenReturn(new BigDecimal("647.50"));
    when(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.HELD))
        .thenReturn(new BigDecimal("352.50"));

    WalletBalance balance = walletService.getWalletBalance(walletId, ownerId, "CUSTOMER");

    assertEquals(new BigDecimal("647.50"), balance.availableBalance());
    assertEquals(new BigDecimal("352.50"), balance.heldBalance());
    assertEquals(new BigDecimal("1000.00"), balance.totalBalance());
  }

  @Test
  void balanceRejectsAnotherUsersWallet() {
    when(walletRepository.findById(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.isOwnedBy(walletId, ownerId, WalletType.CUSTOMER)).thenReturn(false);

    assertThrows(
        DomainExceptions.ForbiddenRequestException.class,
        () -> walletService.getWalletBalance(walletId, ownerId, "CUSTOMER"));

    verify(walletRepository, never())
        .sumAmountByWalletIdAndBucket(any(), any());
  }

  @Test
  void basicCustomerCannotTopUpAboveItsVerificationLimit() {
    when(walletRepository.findById(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.isOwnedBy(walletId, ownerId, WalletType.CUSTOMER)).thenReturn(true);
    when(walletRepository.findCustomerVerificationLevelByWalletId(walletId))
        .thenReturn(Optional.of("BASIC"));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            walletService.topUp(
                walletId,
                new BigDecimal("5000.01"),
                "actor|CUSTOMER",
                ownerId,
                "CUSTOMER"));

    verify(ledgerJpaRepository, never()).save(any());
  }

  @Test
  void verifiedCustomerCannotExceedTenThousandPerTopUp() {
    when(walletRepository.findById(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.isOwnedBy(walletId, ownerId, WalletType.CUSTOMER)).thenReturn(true);
    when(walletRepository.findCustomerVerificationLevelByWalletId(walletId))
        .thenReturn(Optional.of("VERIFIED"));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            walletService.topUp(
                walletId,
                new BigDecimal("10000.01"),
                "actor|CUSTOMER",
                ownerId,
                "CUSTOMER"));

    verify(ledgerJpaRepository, never()).save(any());
  }

  @Test
  void basicCustomerCannotPlaceHoldAboveFiveThousand() {
    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.findCustomerVerificationLevelByWalletId(walletId))
        .thenReturn(Optional.of("BASIC"));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            walletService.placeHold(
                walletId, UUID.randomUUID(), new BigDecimal("5000.01"), "actor|CUSTOMER"));

    verify(holdRepository, never()).save(any());
    verify(ledgerJpaRepository, never()).save(any());
  }

  @Test
  void verifiedCustomerCannotPlaceSingleHoldAboveTenThousand() {
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            walletService.placeHold(
                walletId, UUID.randomUUID(), new BigDecimal("10000.01"), "actor|CUSTOMER"));

    verify(holdRepository, never()).save(any());
    verify(ledgerJpaRepository, never()).save(any());
  }

  @Test
  void placeHoldRejectsDuplicatePaymentHold() {
    UUID paymentId = UUID.randomUUID();
    Hold existing =
        new Hold(
            UUID.randomUUID(),
            walletId,
            paymentId,
            new BigDecimal("50.00"),
            "ACTIVE",
            Instant.now(),
            Instant.now());

    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.findCustomerVerificationLevelByWalletId(walletId))
        .thenReturn(Optional.of("BASIC"));
    when(holdRepository.findByPaymentId(paymentId)).thenReturn(Optional.of(existing));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            walletService.placeHold(
                walletId, paymentId, new BigDecimal("50.00"), "actor|CUSTOMER"));

    verify(holdRepository, never()).save(any());
    verify(ledgerJpaRepository, never()).save(any());
  }

  @Test
  void placeHoldRejectsMissingPaymentIdAndInvalidAmount() {
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            walletService.placeHold(
                walletId, null, new BigDecimal("10.00"), "actor|CUSTOMER"));
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            walletService.placeHold(
                walletId, UUID.randomUUID(), BigDecimal.ZERO, "actor|CUSTOMER"));
  }

  @Test
  void captureRejectsHoldThatIsNotActive() {
    UUID paymentId = UUID.randomUUID();
    Hold captured =
        new Hold(
            UUID.randomUUID(),
            walletId,
            paymentId,
            new BigDecimal("20.00"),
            "CAPTURED",
            Instant.now(),
            Instant.now());

    when(holdRepository.findByPaymentId(paymentId)).thenReturn(Optional.of(captured));
    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> walletService.captureHold(paymentId, "actor|CUSTOMER"));

    verify(ledgerJpaRepository, never()).save(any());
  }

  @Test
  void releaseRejectsHoldThatIsNotActive() {
    UUID paymentId = UUID.randomUUID();
    Hold released =
        new Hold(
            UUID.randomUUID(),
            walletId,
            paymentId,
            new BigDecimal("20.00"),
            "RELEASED",
            Instant.now(),
            Instant.now());

    when(holdRepository.findByPaymentId(paymentId)).thenReturn(Optional.of(released));
    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> walletService.releaseHold(paymentId, "actor|CUSTOMER"));

    verify(ledgerJpaRepository, never()).save(any());
  }

  @Test
  void ledgerReturnsMappedEntriesForWalletOwner() {
    when(walletRepository.findById(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.isOwnedBy(walletId, ownerId, WalletType.CUSTOMER)).thenReturn(true);
    LedgerEntryEntity entry =
        new LedgerEntryEntity(
            UUID.randomUUID(),
            walletId,
            null,
            null,
            null,
            "AVAILABLE",
            new BigDecimal("25.00"),
            "TOP_UP",
            "actor|CUSTOMER",
            "Wallet top-up",
            Instant.now());
    when(ledgerJpaRepository.findTop50ByWalletIdOrderByCreatedAtDesc(walletId))
        .thenReturn(List.of(entry));

    List<LedgerEntryResponse> ledger = walletService.getLedger(walletId, ownerId, "CUSTOMER");

    assertEquals(1, ledger.size());
    assertEquals("TOP_UP", ledger.get(0).entryType());
    assertEquals(new BigDecimal("25.00"), ledger.get(0).amount());
  }

  @Test
  void commissionCreditWritesAnAvailableLedgerEntryForAgent() {
    UUID agentId = UUID.randomUUID();
    Wallet agentWallet = new Wallet(walletId, WalletType.AGENT);
    UUID paymentId = UUID.randomUUID();
    when(walletRepository.findByAgentId(agentId)).thenReturn(Optional.of(agentWallet));
    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(agentWallet));

    walletService.creditCommission(agentId, paymentId, new BigDecimal("2.50"));

    verify(ledgerJpaRepository).save(any(LedgerEntryEntity.class));
    verify(auditLogService).record(
        "SYSTEM",
        "AGENT_COMMISSION_CREDITED",
        "WALLET",
        walletId,
        new BigDecimal("2.50"),
        "COMMISSION",
        null,
        null);
  }

  @Test
  void commissionCreditRejectsNonAgentWallet() {
    UUID agentId = UUID.randomUUID();
    when(walletRepository.findByAgentId(agentId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            walletService.creditCommission(
                agentId, UUID.randomUUID(), new BigDecimal("2.50")));

    verify(ledgerJpaRepository, never()).save(any());
  }

  @Test
  void refundAddsCompensatingAvailableLedgerEntry() {
    UUID paymentId = UUID.randomUUID();
    UUID holdId = UUID.randomUUID();
    Instant now = Instant.now();
    Hold captured =
        new Hold(
            holdId, walletId, paymentId, new BigDecimal("20.00"), "CAPTURED", now, now);
    LedgerEntryEntity captureEntry =
        new LedgerEntryEntity(
            UUID.randomUUID(),
            walletId,
            paymentId,
            holdId,
            null,
            "HELD",
            new BigDecimal("-20.00"),
            "HOLD_CAPTURED",
            "actor|CUSTOMER",
            "Held funds captured",
            now);
    when(holdRepository.findByPaymentId(paymentId)).thenReturn(Optional.of(captured));
    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));
    when(ledgerJpaRepository.findByHoldIdAndEntryTypeAndBucket(
            holdId, "HOLD_CAPTURED", "HELD"))
        .thenReturn(Optional.of(captureEntry));
    when(ledgerJpaRepository.existsByOriginalEntryIdAndEntryType(
            captureEntry.getId(), "CORRECTION"))
        .thenReturn(false);

    Hold refunded = walletService.refundHold(paymentId, "actor|CUSTOMER");

    assertEquals("CAPTURED", refunded.status());
    verify(ledgerJpaRepository).save(any(LedgerEntryEntity.class));
    verify(auditLogService).record(
        "actor|CUSTOMER",
        "WALLET_HOLD_REFUNDED",
        "HOLD",
        holdId,
        new BigDecimal("20.00"),
        "HOLD_REFUNDED",
        null,
        null);
  }

  @Test
  void refundRejectsAlreadyRefundedHold() {
    UUID paymentId = UUID.randomUUID();
    UUID holdId = UUID.randomUUID();
    Instant now = Instant.now();
    Hold captured =
        new Hold(
            holdId, walletId, paymentId, new BigDecimal("20.00"), "CAPTURED", now, now);
    LedgerEntryEntity captureEntry =
        new LedgerEntryEntity(
            UUID.randomUUID(),
            walletId,
            paymentId,
            holdId,
            null,
            "HELD",
            new BigDecimal("-20.00"),
            "HOLD_CAPTURED",
            "actor|CUSTOMER",
            "Held funds captured",
            now);
    when(holdRepository.findByPaymentId(paymentId)).thenReturn(Optional.of(captured));
    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));
    when(ledgerJpaRepository.findByHoldIdAndEntryTypeAndBucket(
            holdId, "HOLD_CAPTURED", "HELD"))
        .thenReturn(Optional.of(captureEntry));
    when(ledgerJpaRepository.existsByOriginalEntryIdAndEntryType(
            captureEntry.getId(), "CORRECTION"))
        .thenReturn(true);

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> walletService.refundHold(paymentId, "actor|CUSTOMER"));

    verify(ledgerJpaRepository, never()).save(any());
  }

  @Test
  void refundRejectsHoldThatWasNotCaptured() {
    UUID paymentId = UUID.randomUUID();
    Hold active =
        new Hold(
            UUID.randomUUID(),
            walletId,
            paymentId,
            new BigDecimal("20.00"),
            "ACTIVE",
            Instant.now(),
            Instant.now());
    when(holdRepository.findByPaymentId(paymentId)).thenReturn(Optional.of(active));
    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> walletService.refundHold(paymentId, "actor|CUSTOMER"));

    verify(ledgerJpaRepository, never()).findByHoldIdAndEntryTypeAndBucket(any(), any(), any());
  }

  @Test
  void placeHoldRejectsPaymentBelowFiveEgpMinimum() {
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            walletService.placeHold(
                walletId, UUID.randomUUID(), new BigDecimal("4.99"), "actor|CUSTOMER"));

    verify(walletRepository, never()).findByIdForUpdate(any());
  }

  @Test
  void verifiedCustomerCanPlaceHoldAtTenThousandLimit() {
    UUID paymentId = UUID.randomUUID();
    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.findCustomerVerificationLevelByWalletId(walletId))
        .thenReturn(Optional.of("VERIFIED"));
    when(holdRepository.findByPaymentId(paymentId)).thenReturn(Optional.empty());
    when(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.AVAILABLE))
        .thenReturn(new BigDecimal("10000.00"));
    when(holdRepository.save(any(Hold.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(ledgerJpaRepository.save(any(LedgerEntryEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Hold hold =
        walletService.placeHold(
            walletId, paymentId, new BigDecimal("10000.00"), "actor|CUSTOMER");

    assertEquals("ACTIVE", hold.status());
    assertEquals(new BigDecimal("10000.00"), hold.amount());
    verify(ledgerJpaRepository, org.mockito.Mockito.times(2)).save(any(LedgerEntryEntity.class));
  }

  @Test
  void basicCustomerCanTopUpAtFiveThousandLimit() {
    when(walletRepository.findById(walletId)).thenReturn(Optional.of(customerWallet));
    when(walletRepository.isOwnedBy(walletId, ownerId, WalletType.CUSTOMER)).thenReturn(true);
    when(walletRepository.findCustomerVerificationLevelByWalletId(walletId))
        .thenReturn(Optional.of("BASIC"));
    when(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.AVAILABLE))
        .thenReturn(new BigDecimal("5000.00"));
    when(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.HELD))
        .thenReturn(BigDecimal.ZERO);
    when(ledgerJpaRepository.save(any(LedgerEntryEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    var response =
        walletService.topUp(
            walletId, new BigDecimal("5000.00"), "actor|CUSTOMER", ownerId, "CUSTOMER");

    assertEquals(new BigDecimal("5000.00"), response.amount());
    verify(ledgerJpaRepository).save(any(LedgerEntryEntity.class));
  }
}
