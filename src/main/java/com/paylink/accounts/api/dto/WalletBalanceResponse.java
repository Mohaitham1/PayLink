package com.paylink.accounts.api.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record WalletBalanceResponse(
        UUID walletId,
        BigDecimal availableBalance,
        BigDecimal heldBalance,
        BigDecimal totalBalance
) {}