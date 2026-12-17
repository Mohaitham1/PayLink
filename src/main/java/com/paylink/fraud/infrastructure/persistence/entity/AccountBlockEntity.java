package com.paylink.fraud.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

/**
 * Defines AccountBlockEntity for the PayLink module.
 */
@Entity
@Table(name = "ACCOUNT_BLOCKS")
public class AccountBlockEntity {
  @Id @Column(name = "id") private UUID id;

  @Column(name = "account_type", nullable = false)
  private String accountType;

  @Column(name = "account_id", nullable = false)
  private UUID accountId;

  @Column(name = "reason_code", nullable = false)
  private String reasonCode;

  @Nationalized
  @Column(name = "reason", nullable = false, length = 1000)
  private String reason;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "blocked_until")
  private Instant blockedUntil;

  @Column(name = "active", nullable = false)
  private boolean active;

  @Column(name = "created_by", nullable = false, length = 150)
  private String createdBy;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "released_by", length = 150)
  private String releasedBy;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "released_at")
  private Instant releasedAt;

  protected AccountBlockEntity() {}

  /**
   * Executes the AccountBlockEntity operation.
   */
  public AccountBlockEntity(
      UUID id,
      String accountType,
      UUID accountId,
      String reasonCode,
      String reason,
      Instant blockedUntil,
      String createdBy,
      Instant createdAt) {
    this.id = id;
    this.accountType = accountType;
    this.accountId = accountId;
    this.reasonCode = reasonCode;
    this.reason = reason;
    this.blockedUntil = blockedUntil;
    this.active = true;
    this.createdBy = createdBy;
    this.createdAt = createdAt;
  }

  public UUID getId() {
    return id;
  }

  public String getAccountType() {
    return accountType;
  }

  public UUID getAccountId() {
    return accountId;
  }

  public String getReasonCode() {
    return reasonCode;
  }

  public String getReason() {
    return reason;
  }

  public boolean isActive() {
    return active;
  }

  public Instant getBlockedUntil() {
    return blockedUntil;
  }

  /**
   * Executes the release operation.
   */
  public void release(String actor, Instant releasedAt) {
    this.active = false;
    this.releasedBy = actor;
    this.releasedAt = releasedAt;
  }
}
