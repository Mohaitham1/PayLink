package com.paylink.shared.audit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** JPA entity for immutable audit records. */
@Entity
@Immutable
@Table(name = "AUDIT_LOG_ENTRIES", schema = "dbo")
public class AuditLogEntryEntity {

  @Id
  @Column(name = "id", nullable = false, updatable = false)
  private UUID id;

  @Column(name = "actor", nullable = false, length = 150, updatable = false)
  private String actor;

  @Column(name = "action", nullable = false, length = 100, updatable = false)
  private String action;

  @Column(name = "entity_type", nullable = false, length = 100, updatable = false)
  private String entityType;

  @Column(name = "entity_id", updatable = false)
  private UUID entityId;

  @Column(name = "amount", precision = 19, scale = 2, updatable = false)
  private BigDecimal amount;

  @Column(name = "reason_code", nullable = false, length = 100, updatable = false)
  private String reasonCode;

  @Column(name = "reason", length = 1000, updatable = false)
  private String reason;

  @Column(name = "details_json", columnDefinition = "nvarchar(max)", updatable = false)
  private String detailsJson;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected AuditLogEntryEntity() {}

  /**
   * Creates an immutable audit log entry.
   *
   * @param id audit entry identifier
   * @param actor actor who performed the action
   * @param action action performed
   * @param entityType type of the affected entity
   * @param entityId identifier of the affected entity
   * @param amount monetary amount associated with the action
   * @param reasonCode reason code for the action
   * @param reason human-readable reason
   * @param detailsJson additional details in JSON format
   * @param createdAt creation timestamp
   */
  public AuditLogEntryEntity(
      UUID id,
      String actor,
      String action,
      String entityType,
      UUID entityId,
      BigDecimal amount,
      String reasonCode,
      String reason,
      String detailsJson,
      Instant createdAt) {
    this.id = id;
    this.actor = actor;
    this.action = action;
    this.entityType = entityType;
    this.entityId = entityId;
    this.amount = amount;
    this.reasonCode = reasonCode;
    this.reason = reason;
    this.detailsJson = detailsJson;
    this.createdAt = createdAt;
  }

  public UUID getId() {
    return id;
  }

  public String getActor() {
    return actor;
  }

  public String getAction() {
    return action;
  }

  public String getEntityType() {
    return entityType;
  }

  public UUID getEntityId() {
    return entityId;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public String getReasonCode() {
    return reasonCode;
  }

  public String getReason() {
    return reason;
  }

  public String getDetailsJson() {
    return detailsJson;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
