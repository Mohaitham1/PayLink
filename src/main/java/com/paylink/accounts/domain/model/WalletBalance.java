package com.paylink.accounts.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

public record WalletBalance(
        UUID walletId,
        BigDecimal availableBalance,
        BigDecimal heldBalance,
        BigDecimal totalBalance
) {}