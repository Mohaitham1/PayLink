package com.paylink.payments.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Defines IdempotencyEntity for the PayLink module.
 */
@Entity
@Table(name = "IDEMPOTENCY_RECORDS")
public class IdempotencyEntity {
  @EmbeddedId private IdempotencyId id;

  @Column(name = "payment_id", nullable = false, unique = true)
  private UUID paymentId;

  @Column(name = "request_hash", nullable = false, length = 128)
  private String requestHash;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  protected IdempotencyEntity() {}

  /**
   * Executes the IdempotencyEntity operation.
   */
  public IdempotencyEntity(
      IdempotencyId id, UUID paymentId, String hash, Instant created, Instant expires) {
    this.id = id;
    this.paymentId = paymentId;
    this.requestHash = hash;
    this.createdAt = created;
    this.expiresAt = expires;
  }

  public UUID getPaymentId() {
    return paymentId;
  }

  public String getRequestHash() {
    return requestHash;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }
}
