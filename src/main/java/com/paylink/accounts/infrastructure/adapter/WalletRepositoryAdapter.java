
package com.paylink.accounts.infrastructure.adapter;

import com.paylink.accounts.domain.model.LedgerBucket;
import com.paylink.accounts.domain.model.Wallet;
import com.paylink.accounts.domain.model.WalletType;
import com.paylink.accounts.domain.repository.WalletRepository;
import com.paylink.accounts.infrastructure.persistence.repository.LedgerJpaRepository;
import com.paylink.accounts.infrastructure.persistence.repository.WalletJpaRepository;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Adapter that implements the wallet repository on top of Spring Data JPA. */
@Repository
public class WalletRepositoryAdapter implements WalletRepository {

  private final WalletJpaRepository walletJpaRepository;
  private final LedgerJpaRepository ledgerJpaRepository;

  public WalletRepositoryAdapter(
      WalletJpaRepository walletJpaRepository, LedgerJpaRepository ledgerJpaRepository) {
    this.walletJpaRepository = walletJpaRepository;
    this.ledgerJpaRepository = ledgerJpaRepository;
  }

  @Override
  public Optional<Wallet> findById(UUID walletId) {
    return walletJpaRepository
        .findById(walletId)
        .map(entity -> new Wallet(entity.getId(), entity.getWalletType()));
  }

  @Override
  public Optional<Wallet> findByIdForUpdate(UUID walletId) {
    return walletJpaRepository
        .findByIdForUpdate(walletId)
        .map(entity -> new Wallet(entity.getId(), entity.getWalletType()));
  }

  @Override
  public BigDecimal sumAmountByWalletIdAndBucket(UUID walletId, LedgerBucket bucket) {
    return ledgerJpaRepository.sumAmountByWalletIdAndBucket(walletId, bucket.name());
  }

  @Override
  public boolean isOwnedBy(UUID walletId, UUID ownerId, WalletType walletType) {
    return switch (walletType) {
      case CUSTOMER -> walletJpaRepository.existsByIdAndCustomerId(walletId, ownerId);
      case AGENT -> walletJpaRepository.existsByIdAndAgentId(walletId, ownerId);
      default -> false;
    };
  }

  @Override
  public Optional<Wallet> findByAgentId(UUID agentId) {
    return walletJpaRepository
        .findByAgentId(agentId)
        .map(entity -> new Wallet(entity.getId(), entity.getWalletType()));
  }

  @Override
  public Optional<String> findCustomerVerificationLevelByWalletId(UUID walletId) {
    return walletJpaRepository.findCustomerVerificationLevelByWalletId(walletId);
  }
}
