package com.paylink.billercatalog.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

/** Domain model of a service offered by a biller. */
public record BillerService(
    UUID id,
    UUID billerId,
    String name,
    AmountSource amountSource,
    BigDecimal minAmount,
    BigDecimal maxAmount,
    boolean active) {}