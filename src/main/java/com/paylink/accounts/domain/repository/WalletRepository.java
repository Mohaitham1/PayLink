package com.paylink.accounts.domain.repository;

import com.paylink.accounts.domain.model.LedgerBucket;
import com.paylink.accounts.domain.model.Wallet;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/** Domain repository for reading wallets and their balances. */
public interface WalletRepository {

  Optional<Wallet> findById(UUID walletId);

  BigDecimal sumAmountByWalletIdAndBucket(UUID walletId, LedgerBucket bucket);
}
