package com.paylink.payments.infrastructure.persistence.entity;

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
 * Defines PaymentHistoryEntity for the PayLink module.
 */
@Entity
@Table(name = "PAYMENT_HISTORY_ENTRIES")
public class PaymentHistoryEntity {
  @Id @Column(name = "id", nullable = false) private UUID id;

  @Column(name = "payment_id", nullable = false)
  private UUID paymentId;

  @Column(name = "from_status", length = 30)
  private String fromStatus;

  @Column(name = "to_status", nullable = false, length = 30)
  private String toStatus;

  @Nationalized
  @Column(name = "reason", length = 500)
  private String reason;

  @Column(name = "actor", length = 150)
  private String actor;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt;

  protected PaymentHistoryEntity() {}

  /**
   * Executes the PaymentHistoryEntity operation.
   */
  public PaymentHistoryEntity(
      UUID id,
      UUID paymentId,
      String fromStatus,
      String toStatus,
      String reason,
      String actor,
      Instant occurredAt) {
    this.id = id;
    this.paymentId = paymentId;
    this.fromStatus = fromStatus;
    this.toStatus = toStatus;
    this.reason = reason;
    this.actor = actor;
    this.occurredAt = occurredAt;
  }

  public UUID getId() {
    return id;
  }

  public UUID getPaymentId() {
    return paymentId;
  }

  public String getFromStatus() {
    return fromStatus;
  }

  public String getToStatus() {
    return toStatus;
  }

  public String getReason() {
    return reason;
  }

  public String getActor() {
    return actor;
  }

  public Instant getOccurredAt() {
    return occurredAt;
  }
}
