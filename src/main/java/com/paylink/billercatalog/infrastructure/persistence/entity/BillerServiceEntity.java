package com.paylink.billercatalog.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.Nationalized;

/** JPA entity that maps a row of the biller services table. */
@Entity
@Table(name = "BILLER_SERVICES")
public class BillerServiceEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "biller_id", nullable = false)
  private UUID billerId;

  @Nationalized
  @Column(name = "name", nullable = false, length = 150)
  private String name;

  @Column(name = "amount_source", nullable = false, length = 20)
  private String amountSource;

  @Column(name = "min_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal minAmount;

  @Column(name = "max_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal maxAmount;

  @Column(name = "active", nullable = false)
  private boolean active;

  protected BillerServiceEntity() {}

  /** Creates a service entity. */
  public BillerServiceEntity(
      UUID id,
      UUID billerId,
      String name,
      String amountSource,
      BigDecimal minAmount,
      BigDecimal maxAmount,
      boolean active) {
    this.id = id;
    this.billerId = billerId;
    this.name = name;
    this.amountSource = amountSource;
    this.minAmount = minAmount;
    this.maxAmount = maxAmount;
    this.active = active;
  }

  public UUID getId() {
    return id;
  }

  public UUID getBillerId() {
    return billerId;
  }

  public String getName() {
    return name;
  }

  public String getAmountSource() {
    return amountSource;
  }

  public BigDecimal getMinAmount() {
    return minAmount;
  }

  public BigDecimal getMaxAmount() {
    return maxAmount;
  }

  public boolean isActive() {
    return active;
  }
}