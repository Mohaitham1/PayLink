
package com.paylink.fees.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** JPA entity mapping a biller promotion. */
@Entity
@Table(name = "PROMOTIONS", schema = "dbo")
public class PromotionEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "biller_id", nullable = false)
  private UUID billerId;

  @Column(name = "name", nullable = false, length = 150)
  private String name;

  @Column(name = "discount_type", nullable = false, length = 20)
  private String discountType;

  @Column(name = "discount_value", nullable = false, precision = 19, scale = 2)
  private BigDecimal discountValue;

  @Column(name = "start_date", nullable = false)
  private LocalDate startDate;

  @Column(name = "end_date", nullable = false)
  private LocalDate endDate;

  @Column(name = "active", nullable = false)
  private boolean active;

  protected PromotionEntity() {}

  public UUID getId() {
    return id;
  }

  public UUID getBillerId() {
    return billerId;
  }

  public String getName() {
    return name;
  }

  public String getDiscountType() {
    return discountType;
  }

  public BigDecimal getDiscountValue() {
    return discountValue;
  }

  public LocalDate getStartDate() {
    return startDate;
  }

  public LocalDate getEndDate() {
    return endDate;
  }

  public boolean isActive() {
    return active;
  }
}
