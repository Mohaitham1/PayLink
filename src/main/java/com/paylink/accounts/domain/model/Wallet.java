package com.paylink.accounts.domain.model;

import java.util.UUID;

public record Wallet(
        UUID id,
        WalletType walletType
) {}