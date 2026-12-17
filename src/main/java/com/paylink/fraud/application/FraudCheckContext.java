package com.paylink.fraud.application;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Defines FraudCheckContext for the PayLink module.
 */
public record FraudCheckContext(
    String accountType,
    UUID accountId,
    BigDecimal billAmount,
    BigDecimal dailyLimit,
    BigDecimal minimumAmount,
    BigDecimal maximumAmount) {}
