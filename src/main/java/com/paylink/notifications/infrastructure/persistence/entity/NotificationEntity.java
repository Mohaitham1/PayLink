package com.paylink.notifications.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

/** JPA entity mapping a row of {@code dbo.NOTIFICATIONS}. */
@Entity
@Table(name = "NOTIFICATIONS")
public class NotificationEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "event_id")
  private UUID eventId;

  @Column(name = "customer_id", nullable = false)
  private UUID customerId;

  @Column(name = "payment_id")
  private UUID paymentId;

  @Column(name = "channel", nullable = false, length = 20)
  private String channel;

  @Column(name = "template_code", nullable = false, length = 100)
  private String templateCode;

  @Column(name = "reason_code", length = 100)
  private String reasonCode;

  @Nationalized
  @Column(name = "rendered_title", length = 200)
  private String renderedTitle;

  @Nationalized
  @Column(name = "rendered_message", length = 1000)
  private String renderedMessage;

  @Column(name = "status", nullable = false, length = 20)
  private String status;

  @Column(name = "retry_count", nullable = false)
  private int retryCount;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "next_retry_at")
  private Instant nextRetryAt;

  @Nationalized
  @Column(name = "last_error", length = 500)
  private String lastError;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected NotificationEntity() {}

  /** Creates a notification JPA entity from its persisted fields. */
  public NotificationEntity(
      UUID id,
      UUID eventId,
      UUID customerId,
      UUID paymentId,
      String channel,
      String templateCode,
      String reasonCode,
      String renderedTitle,
      String renderedMessage,
      String status,
      int retryCount,
      Instant nextRetryAt,
      String lastError,
      Instant createdAt,
      Instant updatedAt) {
    this.id = id;
    this.eventId = eventId;
    this.customerId = customerId;
    this.paymentId = paymentId;
    this.channel = channel;
    this.templateCode = templateCode;
    this.reasonCode = reasonCode;
    this.renderedTitle = renderedTitle;
    this.renderedMessage = renderedMessage;
    this.status = status;
    this.retryCount = retryCount;
    this.nextRetryAt = nextRetryAt;
    this.lastError = lastError;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
  }

  public UUID getId() {
    return id;
  }

  public UUID getEventId() {
    return eventId;
  }

  public UUID getCustomerId() {
    return customerId;
  }

  public UUID getPaymentId() {
    return paymentId;
  }

  public String getChannel() {
    return channel;
  }

  public String getTemplateCode() {
    return templateCode;
  }

  public String getReasonCode() {
    return reasonCode;
  }

  public String getRenderedTitle() {
    return renderedTitle;
  }

  public String getRenderedMessage() {
    return renderedMessage;
  }

  public String getStatus() {
    return status;
  }

  public int getRetryCount() {
    return retryCount;
  }

  public Instant getNextRetryAt() {
    return nextRetryAt;
  }

  public String getLastError() {
    return lastError;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
