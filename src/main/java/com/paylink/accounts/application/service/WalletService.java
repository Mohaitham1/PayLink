
package com.paylink.accounts.application.service;

import com.paylink.accounts.api.dto.AccountDtos.LedgerEntryResponse;
import com.paylink.accounts.api.dto.AccountDtos.TopUpResponse;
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
import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Application service that handles wallet use cases. */
@Service
public class WalletService {

  // General top-up limits
  private static final BigDecimal MIN_TOP_UP_AMOUNT = new BigDecimal("5.00");
  private static final BigDecimal MAX_TOP_UP_AMOUNT = new BigDecimal("10000.00");

  // Customer transaction limits based on verification level
  private static final BigDecimal BASIC_TOP_UP_LIMIT = new BigDecimal("5000.00");
  private static final BigDecimal VERIFIED_TOP_UP_LIMIT = new BigDecimal("10000.00");

  private static final BigDecimal BASIC_HOLD_LIMIT = new BigDecimal("5000.00");
  private static final BigDecimal VERIFIED_HOLD_LIMIT = new BigDecimal("30000.00");

  private final WalletRepository walletRepository;
  private final HoldRepository holdRepository;
  private final LedgerJpaRepository ledgerJpaRepository;
  private final AuditLogService auditLogService;

  /** Creates the wallet service. */
  public WalletService(
      WalletRepository walletRepository,
      HoldRepository holdRepository,
      LedgerJpaRepository ledgerJpaRepository,
      AuditLogService auditLogService) {
    this.walletRepository = walletRepository;
    this.holdRepository = holdRepository;
    this.ledgerJpaRepository = ledgerJpaRepository;
    this.auditLogService = auditLogService;
  }

  /**
   * Returns the current balance for an owned wallet.
   *
   * @param walletId the wallet identifier
   * @param ownerId the authenticated owner identifier
   * @param role the authenticated role
   * @return the calculated wallet balance
   */
  @Transactional(readOnly = true)
  public WalletBalance getWalletBalance(UUID walletId, UUID ownerId, String role) {
    getOwnedWallet(walletId, ownerId, role);
    return calculateBalance(walletId);
  }

  /**
   * Tops up an owned wallet and records the ledger/audit entries.
   *
   * @param walletId the wallet identifier
   * @param amount the top-up amount
   * @param actor the authenticated actor
   * @param ownerId the authenticated owner identifier
   * @param role the authenticated role
   * @return the top-up response
   */
  @Transactional
  public TopUpResponse topUp(
      UUID walletId, BigDecimal amount, String actor, UUID ownerId, String role) {

    Wallet wallet = getOwnedWallet(walletId, ownerId, role);

    BigDecimal maxAmount =
        wallet.walletType() == WalletType.CUSTOMER
            ? getVerificationLimit(walletId, BASIC_TOP_UP_LIMIT, VERIFIED_TOP_UP_LIMIT)
            : MAX_TOP_UP_AMOUNT;

    Money money = validateTopUpAmount(amount, maxAmount);

    UUID entryId = UUID.randomUUID();

    LedgerEntryEntity entry =
        new LedgerEntryEntity(
            entryId,
            walletId,
            null,
            null,
            null,
            LedgerBucket.AVAILABLE.name(),
            money.amount(),
            "TOP_UP",
            actor,
            "Wallet top-up",
            Instant.now());

    ledgerJpaRepository.save(entry);

    auditLogService.record(
        actor, "WALLET_TOP_UP", "WALLET", walletId, money.amount(), "TOP_UP", null, null);

    WalletBalance balance = calculateBalance(walletId);

    return new TopUpResponse(
        walletId,
        entryId,
        money.amount(),
        balance.availableBalance(),
        balance.heldBalance(),
        balance.totalBalance());
  }

  /**
   * Credits an agent wallet with a commission.
   *
   * @param agentId the agent identifier
   * @param paymentId the payment identifier
   * @param amount the commission amount
   */
  @Transactional
  public void creditCommission(UUID agentId, UUID paymentId, BigDecimal amount) {
    if (agentId == null || paymentId == null) {
      throw new DomainExceptions.BadRequestException(
          "agentId and paymentId must not be null");
    }

    Money commission = validatePositiveAmount(amount);

    Wallet agentWallet =
        walletRepository
            .findByAgentId(agentId)
            .orElseThrow(
                () -> new DomainExceptions.NotFoundRequestException(
                    "Agent wallet not found"));

    Wallet lockedWallet = getWalletForUpdate(agentWallet.id());

    if (lockedWallet.walletType() != WalletType.AGENT) {
      throw new DomainExceptions.BadRequestException(
          "Commission can only be credited to an agent wallet");
    }

    saveLedgerEntry(
        lockedWallet.id(),
        paymentId,
        null,
        LedgerBucket.AVAILABLE,
        commission.amount(),
        "COMMISSION",
        "SYSTEM",
        "Agent commission");

    auditLogService.record(
        "SYSTEM",
        "AGENT_COMMISSION_CREDITED",
        "WALLET",
        lockedWallet.id(),
        commission.amount(),
        "COMMISSION",
        null,
        null);
  }

  /**
   * Returns recent ledger entries for an owned wallet.
   *
   * @param walletId the wallet identifier
   * @param ownerId the authenticated owner identifier
   * @param role the authenticated role
   * @return the latest ledger entries
   */
  @Transactional(readOnly = true)
  public List<LedgerEntryResponse> getLedger(UUID walletId, UUID ownerId, String role) {
    getOwnedWallet(walletId, ownerId, role);

    return ledgerJpaRepository.findTop50ByWalletIdOrderByCreatedAtDesc(walletId).stream()
        .map(
            entry ->
                new LedgerEntryResponse(
                    entry.getId(),
                    entry.getBucket(),
                    entry.getAmount(),
                    entry.getEntryType(),
                    entry.getActor(),
                    entry.getReason(),
                    entry.getCreatedAt()))
        .toList();
  }

  /**
   * Moves money from AVAILABLE to HELD for a payment.
   *
   * @param walletId the wallet identifier
   * @param paymentId the payment identifier
   * @param amount the amount to hold
   * @param actor the authenticated actor
   * @return the created hold
   */
  @Transactional(noRollbackFor = DomainExceptions.BadRequestException.class)
  public Hold placeHold(UUID walletId, UUID paymentId, BigDecimal amount, String actor) {
    if (paymentId == null) {
      throw new DomainExceptions.BadRequestException("paymentId must not be null");
    }

    Money money = validatePositiveAmount(amount);
    Wallet wallet = getWalletForUpdate(walletId);
    return placeHoldForLockedWallet(wallet, paymentId, money, actor);
  }

  private Hold placeHoldForLockedWallet(
      Wallet wallet, UUID paymentId, Money money, String actor) {
    if (wallet.walletType() == WalletType.CUSTOMER) {
      validateHoldLimit(wallet.id(), money.amount());
    }

    if (holdRepository.findByPaymentId(paymentId).isPresent()) {
      throw new DomainExceptions.BadRequestException(
          "A hold already exists for this payment");
    }

    BigDecimal available =
        walletRepository.sumAmountByWalletIdAndBucket(wallet.id(), LedgerBucket.AVAILABLE);

    if (available.compareTo(money.amount()) < 0) {
      throw new DomainExceptions.BadRequestException("Insufficient available balance");
    }

    Instant now = Instant.now();
    UUID holdId = UUID.randomUUID();

    Hold hold =
        new Hold(holdId, wallet.id(), paymentId, money.amount(), "ACTIVE", now, now);

    holdRepository.save(hold);

    saveLedgerEntry(
        wallet.id(),
        paymentId,
        holdId,
        LedgerBucket.AVAILABLE,
        money.amount().negate(),
        "HOLD_PLACED",
        actor,
        "Funds held for payment");

    saveLedgerEntry(
        wallet.id(),
        paymentId,
        holdId,
        LedgerBucket.HELD,
        money.amount(),
        "HOLD_PLACED",
        actor,
        "Funds held for payment");

    auditLogService.record(
        actor, "WALLET_HOLD_PLACED", "HOLD", holdId, money.amount(), "HOLD_PLACED", null, null);

    return hold;
  }

  /**
   * Captures an active hold by removing its amount from HELD.
   *
   * @param paymentId the payment identifier
   * @param actor the authenticated actor
   * @return the updated hold
   */
  @Transactional
  public Hold captureHold(UUID paymentId, String actor) {
    Hold hold = getHoldForUpdate(paymentId);

    if (!"ACTIVE".equals(hold.status())) {
      throw new DomainExceptions.BadRequestException("Hold is not active");
    }

    Instant now = Instant.now();

    saveLedgerEntry(
        hold.walletId(),
        hold.paymentId(),
        hold.id(),
        LedgerBucket.HELD,
        hold.amount().negate(),
        "HOLD_CAPTURED",
        actor,
        "Held funds captured");

    Hold captured =
        new Hold(
            hold.id(),
            hold.walletId(),
            hold.paymentId(),
            hold.amount(),
            "CAPTURED",
            hold.createdAt(),
            now);

    holdRepository.save(captured);

    auditLogService.record(
        actor,
        "WALLET_HOLD_CAPTURED",
        "HOLD",
        hold.id(),
        hold.amount(),
        "HOLD_CAPTURED",
        null,
        null);

    return captured;
  }

  /**
   * Releases an active hold by moving its amount back to AVAILABLE.
   *
   * @param paymentId the payment identifier
   * @param actor the authenticated actor
   * @return the updated hold
   */
  @Transactional
  public Hold releaseHold(UUID paymentId, String actor) {
    Hold hold = getHoldForUpdate(paymentId);

    if (!"ACTIVE".equals(hold.status())) {
      throw new DomainExceptions.BadRequestException("Hold is not active");
    }

    Instant now = Instant.now();

    saveLedgerEntry(
        hold.walletId(),
        hold.paymentId(),
        hold.id(),
        LedgerBucket.HELD,
        hold.amount().negate(),
        "HOLD_RELEASED",
        actor,
        "Held funds released");

    saveLedgerEntry(
        hold.walletId(),
        hold.paymentId(),
        hold.id(),
        LedgerBucket.AVAILABLE,
        hold.amount(),
        "HOLD_RELEASED",
        actor,
        "Held funds released");

    Hold released =
        new Hold(
            hold.id(),
            hold.walletId(),
            hold.paymentId(),
            hold.amount(),
            "RELEASED",
            hold.createdAt(),
            now);

    holdRepository.save(released);

    auditLogService.record(
        actor,
        "WALLET_HOLD_RELEASED",
        "HOLD",
        hold.id(),
        hold.amount(),
        "HOLD_RELEASED",
        null,
        null);

    return released;
  }

  /**
   * Refunds a captured hold by adding a compensating ledger entry.
   *
   * @param paymentId the payment identifier
   * @param actor the authenticated actor
   * @return the refunded hold
   */
  @Transactional
  public Hold refundHold(UUID paymentId, String actor) {
    Hold hold = getHoldForUpdate(paymentId);

    if (!"CAPTURED".equals(hold.status())) {
      throw new DomainExceptions.BadRequestException(
          "Only captured holds can be refunded");
    }

    LedgerEntryEntity captureEntry =
        ledgerJpaRepository
            .findByHoldIdAndEntryTypeAndBucket(
                hold.id(), "HOLD_CAPTURED", LedgerBucket.HELD.name())
            .orElseThrow(
                () -> new DomainExceptions.NotFoundRequestException(
                    "Original capture entry not found"));

    if (ledgerJpaRepository.existsByOriginalEntryIdAndEntryType(
        captureEntry.getId(), "CORRECTION")) {
      throw new DomainExceptions.BadRequestException(
          "This hold has already been refunded");
    }

    saveRefundLedgerEntry(hold, captureEntry, actor);

    auditLogService.record(
        actor,
        "WALLET_HOLD_REFUNDED",
        "HOLD",
        hold.id(),
        hold.amount(),
        "HOLD_REFUNDED",
        null,
        null);

    return hold;
  }

  private void saveRefundLedgerEntry(
      Hold hold, LedgerEntryEntity originalEntry, String actor) {

    LedgerEntryEntity refundEntry =
        new LedgerEntryEntity(
            UUID.randomUUID(),
            hold.walletId(),
            hold.paymentId(),
            hold.id(),
            originalEntry.getId(),
            LedgerBucket.AVAILABLE.name(),
            hold.amount(),
            "CORRECTION",
            actor,
            "Refund for captured hold",
            Instant.now());

    ledgerJpaRepository.save(refundEntry);
  }

  /** Places a hold after verifying wallet ownership. */
  @Transactional
  public Hold placeHoldForOwner(
      UUID walletId,
      UUID paymentId,
      BigDecimal amount,
      String actor,
      UUID ownerId,
      String role) {

    if (paymentId == null) {
      throw new DomainExceptions.BadRequestException("paymentId must not be null");
    }

    Money money = validatePositiveAmount(amount);
    Wallet lockedWallet = getOwnedWalletForUpdate(walletId, ownerId, role);
    return placeHoldForLockedWallet(lockedWallet, paymentId, money, actor);
  }

  /** Captures a hold after verifying wallet ownership. */
  @Transactional
  public Hold captureHoldForOwner(
      UUID paymentId, String actor, UUID ownerId, String role) {

    getOwnedHold(paymentId, ownerId, role);
    return captureHold(paymentId, actor);
  }

  /** Releases a hold after verifying wallet ownership. */
  @Transactional
  public Hold releaseHoldForOwner(
      UUID paymentId, String actor, UUID ownerId, String role) {

    getOwnedHold(paymentId, ownerId, role);
    return releaseHold(paymentId, actor);
  }

  /** Refunds a hold after verifying wallet ownership. */
  @Transactional
  public Hold refundHoldForOwner(
      UUID paymentId, String actor, UUID ownerId, String role) {

    getOwnedHold(paymentId, ownerId, role);
    return refundHold(paymentId, actor);
  }

  private Hold getOwnedHold(UUID paymentId, UUID ownerId, String role) {
    if (paymentId == null) {
      throw new DomainExceptions.BadRequestException("paymentId must not be null");
    }

    Hold hold =
        holdRepository
            .findByPaymentId(paymentId)
            .orElseThrow(
                () -> new DomainExceptions.NotFoundRequestException("Hold not found"));

    getOwnedWallet(hold.walletId(), ownerId, role);
    return hold;
  }

  private Hold getHoldForUpdate(UUID paymentId) {
    if (paymentId == null) {
      throw new DomainExceptions.BadRequestException("paymentId must not be null");
    }

    Hold hold =
        holdRepository
            .findByPaymentId(paymentId)
            .orElseThrow(
                () -> new DomainExceptions.NotFoundRequestException("Hold not found"));

    getWalletForUpdate(hold.walletId());

    return holdRepository
        .findByPaymentId(paymentId)
        .orElseThrow(
            () -> new DomainExceptions.NotFoundRequestException("Hold not found"));
  }

  private Wallet getWalletForUpdate(UUID walletId) {
    return walletRepository
        .findByIdForUpdate(walletId)
        .orElseThrow(
            () -> new DomainExceptions.NotFoundRequestException("Wallet not found"));
  }

  private void saveLedgerEntry(
      UUID walletId,
      UUID paymentId,
      UUID holdId,
      LedgerBucket bucket,
      BigDecimal amount,
      String entryType,
      String actor,
      String reason) {

    LedgerEntryEntity entry =
        new LedgerEntryEntity(
            UUID.randomUUID(),
            walletId,
            paymentId,
            holdId,
            null,
            bucket.name(),
            amount,
            entryType,
            actor,
            reason,
            Instant.now());

    ledgerJpaRepository.save(entry);
  }

  private Money validateTopUpAmount(BigDecimal amount, BigDecimal maxAmount) {
    if (amount == null
        || amount.compareTo(MIN_TOP_UP_AMOUNT) < 0
        || amount.compareTo(maxAmount) > 0
        || amount.compareTo(MAX_TOP_UP_AMOUNT) > 0) {
      throw new DomainExceptions.BadRequestException("AMOUNT_OUT_OF_RANGE");
    }

    return validatePositiveAmount(amount);
  }

  private void validateHoldLimit(UUID walletId, BigDecimal amount) {
    BigDecimal maxAmount =
        getVerificationLimit(walletId, BASIC_HOLD_LIMIT, VERIFIED_HOLD_LIMIT);

    if (amount.compareTo(maxAmount) > 0) {
      throw new DomainExceptions.BadRequestException("HOLD_AMOUNT_OUT_OF_RANGE");
    }
  }

  private BigDecimal getVerificationLimit(
      UUID walletId, BigDecimal basicLimit, BigDecimal verifiedLimit) {

    String verificationLevel =
        walletRepository
            .findCustomerVerificationLevelByWalletId(walletId)
            .orElseThrow(
                () -> new DomainExceptions.NotFoundRequestException(
                    "Customer verification level not found"));

    if ("VERIFIED".equalsIgnoreCase(verificationLevel)) {
      return verifiedLimit;
    }

    return basicLimit;
  }

  private Money validatePositiveAmount(BigDecimal amount) {
    if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
      throw new DomainExceptions.BadRequestException("amount must be greater than 0");
    }

    try {
      return Money.of(amount);
    } catch (ArithmeticException exception) {
      throw new DomainExceptions.BadRequestException(
          "amount must have no more than 2 decimal places");
    }
  }

  private Wallet getOwnedWalletForUpdate(UUID walletId, UUID ownerId, String role) {
    Wallet wallet = getWalletForUpdate(walletId);

    WalletType walletType = null;

    if ("CUSTOMER".equals(role)) {
      walletType = WalletType.CUSTOMER;
    } else if ("AGENT".equals(role)) {
      walletType = WalletType.AGENT;
    }

    if (walletType == null || !walletRepository.isOwnedBy(walletId, ownerId, walletType)) {
      throw new DomainExceptions.ForbiddenRequestException(
          "You are not allowed to access this wallet");
    }

    return wallet;
  }

  private Wallet getOwnedWallet(UUID walletId, UUID ownerId, String role) {
    Wallet wallet =
        walletRepository
            .findById(walletId)
            .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("Wallet not found"));

    WalletType walletType = null;

    if ("CUSTOMER".equals(role)) {
      walletType = WalletType.CUSTOMER;
    } else if ("AGENT".equals(role)) {
      walletType = WalletType.AGENT;
    }

    if (walletType == null || !walletRepository.isOwnedBy(walletId, ownerId, walletType)) {
      throw new DomainExceptions.ForbiddenRequestException(
          "You are not allowed to access this wallet");
    }

    return wallet;
  }

  private WalletBalance calculateBalance(UUID walletId) {
    BigDecimal available =
        Money.of(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.AVAILABLE))
            .amount();

    BigDecimal held =
        Money.of(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.HELD))
            .amount();

    BigDecimal total = Money.of(available).add(Money.of(held)).amount();

    return new WalletBalance(walletId, available, held, total);
  }
}
