package com.paylink.reconciliation.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

/** JPA entity mapping a row of {@code dbo.SETTLEMENT_FILES}. */
@Entity
@Table(name = "SETTLEMENT_FILES")
public class SettlementFileEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "biller_id", nullable = false)
  private UUID billerId;

  @Column(name = "business_date", nullable = false)
  private LocalDate businessDate;

  @Nationalized
  @Column(name = "file_name", nullable = false, length = 255)
  private String fileName;

  @Column(name = "content_hash", length = 128)
  private String contentHash;

  @Column(name = "status", nullable = false, length = 20)
  private String status;

  @Column(name = "total_lines", nullable = false)
  private int totalLines;

  @Column(name = "matched_count", nullable = false)
  private int matchedCount;

  @Column(name = "difference_count", nullable = false)
  private int differenceCount;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "completed_at")
  private Instant completedAt;

  protected SettlementFileEntity() {}

  /** Creates a settlement file entity. */
  public SettlementFileEntity(
      UUID id,
      UUID billerId,
      LocalDate businessDate,
      String fileName,
      String contentHash,
      String status,
      int totalLines,
      int matchedCount,
      int differenceCount,
      Instant createdAt,
      Instant completedAt) {
    this.id = id;
    this.billerId = billerId;
    this.businessDate = businessDate;
    this.fileName = fileName;
    this.contentHash = contentHash;
    this.status = status;
    this.totalLines = totalLines;
    this.matchedCount = matchedCount;
    this.differenceCount = differenceCount;
    this.createdAt = createdAt;
    this.completedAt = completedAt;
  }

  public UUID getId() {
    return id;
  }

  public UUID getBillerId() {
    return billerId;
  }

  public LocalDate getBusinessDate() {
    return businessDate;
  }

  public String getFileName() {
    return fileName;
  }

  public String getContentHash() {
    return contentHash;
  }

  public String getStatus() {
    return status;
  }

  public int getTotalLines() {
    return totalLines;
  }

  public int getMatchedCount() {
    return matchedCount;
  }

  public int getDifferenceCount() {
    return differenceCount;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getCompletedAt() {
    return completedAt;
  }
}
