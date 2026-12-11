package com.paylink.accounts.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** JPA entity that maps a row of the ledger entries table. */
@Entity
@Table(name = "LEDGER_ENTRIES", schema = "dbo")
public class LedgerEntryEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "wallet_id", nullable = false)
  private UUID walletId;

  @Column(name = "payment_id")
  private UUID paymentId;

  @Column(name = "hold_id")
  private UUID holdId;

  @Column(name = "original_entry_id")
  private UUID originalEntryId;

  @Column(name = "bucket", nullable = false, length = 20)
  private String bucket;

  @Column(name = "amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @Column(name = "entry_type", nullable = false, length = 30)
  private String entryType;

  @Column(name = "actor", length = 150)
  private String actor;

  @Column(name = "reason", length = 500, columnDefinition = "NVARCHAR(500)")
  private String reason;
  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected LedgerEntryEntity() {}

  /** Creates a ledger entry entity. */
  public LedgerEntryEntity(
      UUID id,
      UUID walletId,
      UUID paymentId,
      UUID holdId,
      UUID originalEntryId,
      String bucket,
      BigDecimal amount,
      String entryType,
      String actor,
      String reason,
      Instant createdAt) {
    this.id = id;
    this.walletId = walletId;
    this.paymentId = paymentId;
    this.holdId = holdId;
    this.originalEntryId = originalEntryId;
    this.bucket = bucket;
    this.amount = amount;
    this.entryType = entryType;
    this.actor = actor;
    this.reason = reason;
    this.createdAt = createdAt;
  }

  public UUID getId() {
    return id;
  }

  public UUID getWalletId() {
    return walletId;
  }

  public UUID getPaymentId() {
    return paymentId;
  }

  public UUID getHoldId() {
    return holdId;
  }

  public UUID getOriginalEntryId() {
    return originalEntryId;
  }

  public String getBucket() {
    return bucket;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public String getEntryType() {
    return entryType;
  }

  public String getActor() {
    return actor;
  }

  public String getReason() {
    return reason;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
