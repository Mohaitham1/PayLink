package com.paylink.reconciliation.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

/** JPA entity mapping a row of {@code dbo.RECONCILIATION_DIFFERENCES}. */
@Entity
@Table(name = "RECONCILIATION_DIFFERENCES")
public class ReconciliationDifferenceEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "settlement_file_id", nullable = false)
  private UUID settlementFileId;

  @Column(name = "payment_id")
  private UUID paymentId;

  @Column(name = "paylink_reference", length = 100)
  private String paylinkReference;

  @Column(name = "biller_reference", length = 150)
  private String billerReference;

  @Column(name = "difference_type", nullable = false, length = 50)
  private String differenceType;

  @Column(name = "paylink_amount", precision = 19, scale = 2)
  private BigDecimal paylinkAmount;

  @Column(name = "settlement_amount", precision = 19, scale = 2)
  private BigDecimal settlementAmount;

  @Column(name = "review_status", nullable = false, length = 30)
  private String reviewStatus;

  @Nationalized
  @Column(name = "note", length = 1000)
  private String note;

  @Column(name = "reviewed_by", length = 150)
  private String reviewedBy;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "reviewed_at")
  private Instant reviewedAt;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected ReconciliationDifferenceEntity() {}

  /** Creates a reconciliation difference entity. */
  public ReconciliationDifferenceEntity(
      UUID id,
      UUID settlementFileId,
      UUID paymentId,
      String paylinkReference,
      String billerReference,
      String differenceType,
      BigDecimal paylinkAmount,
      BigDecimal settlementAmount,
      String reviewStatus,
      String note,
      String reviewedBy,
      Instant reviewedAt,
      Instant createdAt) {
    this.id = id;
    this.settlementFileId = settlementFileId;
    this.paymentId = paymentId;
    this.paylinkReference = paylinkReference;
    this.billerReference = billerReference;
    this.differenceType = differenceType;
    this.paylinkAmount = paylinkAmount;
    this.settlementAmount = settlementAmount;
    this.reviewStatus = reviewStatus;
    this.note = note;
    this.reviewedBy = reviewedBy;
    this.reviewedAt = reviewedAt;
    this.createdAt = createdAt;
  }

  public UUID getId() {
    return id;
  }

  public UUID getSettlementFileId() {
    return settlementFileId;
  }

  public UUID getPaymentId() {
    return paymentId;
  }

  public String getPaylinkReference() {
    return paylinkReference;
  }

  public String getBillerReference() {
    return billerReference;
  }

  public String getDifferenceType() {
    return differenceType;
  }

  public BigDecimal getPaylinkAmount() {
    return paylinkAmount;
  }

  public BigDecimal getSettlementAmount() {
    return settlementAmount;
  }

  public String getReviewStatus() {
    return reviewStatus;
  }

  public String getNote() {
    return note;
  }

  public String getReviewedBy() {
    return reviewedBy;
  }

  public Instant getReviewedAt() {
    return reviewedAt;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
