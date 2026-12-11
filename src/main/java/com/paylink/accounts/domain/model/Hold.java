
package com.paylink.accounts.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Domain model representing a wallet hold. */
public record Hold(
    UUID id,
    UUID walletId,
    UUID paymentId,
    BigDecimal amount,
    String status,
    Instant createdAt,
    Instant updatedAt) {}
