package com.paylink.fees.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** JPA entity mapping an agent commission. */
@Entity
@Table(name = "COMMISSIONS", schema = "dbo")
public class CommissionEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "payment_id", nullable = false, unique = true)
  private UUID paymentId;

  @Column(name = "agent_id", nullable = false)
  private UUID agentId;

  @Column(name = "amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @Column(name = "status", nullable = false, length = 20)
  private String status;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected CommissionEntity() {}

  /**
   * Creates a commission entity.
   *
   * @param id the commission identifier
   * @param paymentId the payment identifier
   * @param agentId the agent identifier
   * @param amount the commission amount
   * @param status the commission status
   * @param createdAt the creation timestamp
   */
  public CommissionEntity(
      UUID id,
      UUID paymentId,
      UUID agentId,
      BigDecimal amount,
      String status,
      Instant createdAt) {
    this.id = id;
    this.paymentId = paymentId;
    this.agentId = agentId;
    this.amount = amount;
    this.status = status;
    this.createdAt = createdAt;
  }
}