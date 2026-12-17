package com.paylink.fraud.application;

import com.paylink.fraud.api.dto.FraudDtos.AccountBlockRequest;
import com.paylink.fraud.api.dto.FraudDtos.AccountBlockResponse;
import com.paylink.fraud.infrastructure.persistence.entity.AccountBlockEntity;
import com.paylink.fraud.infrastructure.persistence.repository.AccountBlockJpaRepository;
import com.paylink.shared.audit.service.AuditLogService;
import com.paylink.shared.exception.DomainExceptions;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Defines FraudAccountBlockService for the PayLink module.
 */
@Service
public class FraudAccountBlockService {
  private final AccountBlockJpaRepository blocks;
  private final AuditLogService audit;

  public FraudAccountBlockService(AccountBlockJpaRepository blocks, AuditLogService audit) {
    this.blocks = blocks;
    this.audit = audit;
  }

  /**
   * Executes the block operation.
   */
  @Transactional
  public AccountBlockResponse block(
      String accountType, UUID accountId, AccountBlockRequest request, String actor) {
    String type = normalizeType(accountType);
    Instant now = Instant.now();
    List<AccountBlockEntity> existing =
        blocks.findByAccountTypeAndAccountIdAndActiveTrue(type, accountId);
    boolean hasCurrentBlock =
        existing.stream()
            .anyMatch(
                block ->
                    block.getBlockedUntil() == null || block.getBlockedUntil().isAfter(now));
    if (hasCurrentBlock) {
      throw new DomainExceptions.ConflictRequestException("Account already has an active block");
    }
    existing.forEach(block -> block.release("SYSTEM|FRAUD", now));
    if (!existing.isEmpty()) {
      blocks.saveAll(existing);
    }
    AccountBlockEntity block =
        blocks.save(
            new AccountBlockEntity(
                UUID.randomUUID(),
                type,
                accountId,
                request.reasonCode(),
                request.reason(),
                null,
                actor,
                now));
    audit.record(
        actor,
        "ACCOUNT_BLOCKED",
        "ACCOUNT_BLOCK",
        block.getId(),
        null,
        request.reasonCode(),
        request.reason(),
        null);
    return toResponse(block);
  }

  /**
   * Executes the unblock operation.
   */
  @Transactional
  public int unblock(String accountType, UUID accountId, String reason, String actor) {
    String type = normalizeType(accountType);
    List<AccountBlockEntity> active =
        blocks.findByAccountTypeAndAccountIdAndActiveTrue(type, accountId);
    if (active.isEmpty()) {
      throw new DomainExceptions.NotFoundRequestException("No active account block was found");
    }
    Instant now = Instant.now();
    active.forEach(block -> block.release(actor, now));
    blocks.saveAll(active);
    audit.record(
        actor,
        "ACCOUNT_UNBLOCKED",
        "ACCOUNT",
        accountId,
        null,
        "ACCOUNT_UNBLOCKED",
        reason,
        null);
    return active.size();
  }

  private String normalizeType(String accountType) {
    String type = accountType.toUpperCase();
    if (!type.equals("CUSTOMER") && !type.equals("AGENT")) {
      throw new DomainExceptions.BadRequestException("Account type must be CUSTOMER or AGENT");
    }
    return type;
  }

  private AccountBlockResponse toResponse(AccountBlockEntity block) {
    return new AccountBlockResponse(
        block.getId(),
        block.getAccountType(),
        block.getAccountId(),
        block.getReasonCode(),
        block.getReason(),
        block.getBlockedUntil(),
        block.isActive());
  }
}
