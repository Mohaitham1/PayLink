package com.paylink.accounts.api.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Response body describing the balances of a wallet.
 *
 * @param walletId the wallet identifier
 * @param availableBalance the balance that can be spent
 * @param heldBalance the balance that is currently on hold
 * @param totalBalance the sum of available and held balances
 */
public record WalletBalanceResponse(
    UUID walletId, BigDecimal availableBalance, BigDecimal heldBalance, BigDecimal totalBalance) {}
