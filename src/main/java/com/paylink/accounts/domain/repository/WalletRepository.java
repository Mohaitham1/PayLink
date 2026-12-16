
package com.paylink.accounts.domain.repository;

import com.paylink.accounts.domain.model.LedgerBucket;
import com.paylink.accounts.domain.model.Wallet;
import com.paylink.accounts.domain.model.WalletType;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/** Domain repository for reading wallets and their balances. */
public interface WalletRepository {

  Optional<Wallet> findById(UUID walletId);

  Optional<Wallet> findByIdForUpdate(UUID walletId);

  BigDecimal sumAmountByWalletIdAndBucket(UUID walletId, LedgerBucket bucket);

  boolean isOwnedBy(UUID walletId, UUID ownerId, WalletType walletType);

  Optional<Wallet> findByAgentId(UUID agentId);

  Optional<String> findCustomerVerificationLevelByWalletId(UUID walletId);
}
