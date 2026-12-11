package com.paylink.fees.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Represents an agent commission. */
public record Commission(
    UUID id,
    UUID paymentId,
    UUID agentId,
    BigDecimal amount,
    String status,
    Instant createdAt) {}