package com.paylink.billers.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** JPA entity that maps a row of the payment retries table. */
@Entity
@Table(name = "PAYMENT_RETRIES")
public class PaymentRetryEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "payment_id", nullable = false)
  private UUID paymentId;

  @Column(name = "attempt_number", nullable = false)
  private int attemptNumber;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "scheduled_at", nullable = false)
  private Instant scheduledAt;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "executed_at")
  private Instant executedAt;

  @Column(name = "status", nullable = false, length = 20)
  private String status;

  protected PaymentRetryEntity() {}

  /** Creates a pending retry. */
  public PaymentRetryEntity(
      UUID id, UUID paymentId, int attemptNumber, Instant scheduledAt, String status) {
    this.id = id;
    this.paymentId = paymentId;
    this.attemptNumber = attemptNumber;
    this.scheduledAt = scheduledAt;
    this.status = status;
  }

  /** Marks the retry as done with the given status. */
  public void finish(String newStatus, Instant at) {
    this.status = newStatus;
    this.executedAt = at;
  }

  public UUID getId() {
    return id;
  }

  public UUID getPaymentId() {
    return paymentId;
  }

  public int getAttemptNumber() {
    return attemptNumber;
  }

  public Instant getScheduledAt() {
    return scheduledAt;
  }

  public String getStatus() {
    return status;
  }
}