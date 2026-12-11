
package com.paylink.fees.infrastructure.persistence.entity;

import com.paylink.fees.domain.model.FeeStrategyType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

/** JPA entity that maps a row of the fee configurations table. */
@Entity
@Table(name = "FEE_CONFIGS", schema = "dbo")
public class FeeConfigEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "biller_service_id", nullable = false, unique = true)
  private UUID billerServiceId;

  @Enumerated(EnumType.STRING)
  @Column(name = "strategy_type", nullable = false, length = 30)
  private FeeStrategyType strategyType;

  @Column(name = "fixed_amount", precision = 19, scale = 2)
  private BigDecimal fixedAmount;

  @Column(name = "percentage_rate", precision = 9, scale = 4)
  private BigDecimal percentageRate;

  @Column(name = "minimum_fee", precision = 19, scale = 2)
  private BigDecimal minimumFee;

  @Column(name = "threshold_amount", precision = 19, scale = 2)
  private BigDecimal thresholdAmount;

  @Column(name = "lower_tier_fee", precision = 19, scale = 2)
  private BigDecimal lowerTierFee;

  @Column(name = "upper_tier_fee", precision = 19, scale = 2)
  private BigDecimal upperTierFee;

  @Column(name = "active", nullable = false)
  private boolean active;

  protected FeeConfigEntity() {}

  public UUID getId() {
    return id;
  }

  public UUID getBillerServiceId() {
    return billerServiceId;
  }

  public FeeStrategyType getStrategyType() {
    return strategyType;
  }

  public BigDecimal getFixedAmount() {
    return fixedAmount;
  }

  public BigDecimal getPercentageRate() {
    return percentageRate;
  }

  public BigDecimal getMinimumFee() {
    return minimumFee;
  }

  public BigDecimal getThresholdAmount() {
    return thresholdAmount;
  }

  public BigDecimal getLowerTierFee() {
    return lowerTierFee;
  }

  public BigDecimal getUpperTierFee() {
    return upperTierFee;
  }

  public boolean isActive() {
    return active;
  }
}
