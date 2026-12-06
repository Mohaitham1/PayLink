package com.paylink.accounts.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Domain model of the balances of a wallet.
 *
 * @param walletId the wallet identifier
 * @param availableBalance the balance that can be spent
 * @param heldBalance the balance that is currently on hold
 * @param totalBalance the sum of available and held balances
 */
public record WalletBalance(
    UUID walletId, BigDecimal availableBalance, BigDecimal heldBalance, BigDecimal totalBalance) {}
