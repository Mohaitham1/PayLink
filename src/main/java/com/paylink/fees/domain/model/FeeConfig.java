
package com.paylink.fees.domain.model;

import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.util.UUID;

/** Domain model representing a biller service fee configuration. */
public record FeeConfig(
    UUID id,
    UUID billerServiceId,
    FeeStrategyType strategyType,
    Money fixedAmount,
    BigDecimal percentageRate,
    Money minimumFee,
    Money thresholdAmount,
    Money lowerTierFee,
    Money upperTierFee,
    boolean active) {}
