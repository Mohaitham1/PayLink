package com.paylink.reconciliation.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

/** JPA entity mapping a row of {@code dbo.SETTLEMENT_LINES}. */
@Entity
@Table(name = "SETTLEMENT_LINES")
public class SettlementLineEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "settlement_file_id", nullable = false)
  private UUID settlementFileId;

  @Column(name = "biller_reference", length = 150)
  private String billerReference;

  @Column(name = "paylink_reference", length = 100)
  private String paylinkReference;

  @Column(name = "amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @Column(name = "biller_status", length = 30)
  private String billerStatus;

  protected SettlementLineEntity() {}

  /** Creates a settlement line entity. */
  public SettlementLineEntity(
      UUID id,
      UUID settlementFileId,
      String billerReference,
      String paylinkReference,
      BigDecimal amount,
      String billerStatus) {
    this.id = id;
    this.settlementFileId = settlementFileId;
    this.billerReference = billerReference;
    this.paylinkReference = paylinkReference;
    this.amount = amount;
    this.billerStatus = billerStatus;
  }

  public UUID getId() {
    return id;
  }

  public UUID getSettlementFileId() {
    return settlementFileId;
  }

  public String getBillerReference() {
    return billerReference;
  }

  public String getPaylinkReference() {
    return paylinkReference;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public String getBillerStatus() {
    return billerStatus;
  }
}
