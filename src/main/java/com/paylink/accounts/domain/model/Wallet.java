package com.paylink.accounts.domain.model;

import java.util.UUID;

/**
 * Domain model of a wallet.
 *
 * @param id the wallet identifier
 * @param walletType the type of the wallet
 */
public record Wallet(UUID id, WalletType walletType) {}
