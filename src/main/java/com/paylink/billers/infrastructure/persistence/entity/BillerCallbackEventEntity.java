package com.paylink.billers.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** JPA entity that maps a row of the biller callback events table. */
@Entity
@Table(name = "BILLER_CALLBACK_EVENTS")
public class BillerCallbackEventEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "biller_id", nullable = false)
  private UUID billerId;

  @Column(name = "payment_id")
  private UUID paymentId;

  @Column(name = "callback_reference", nullable = false, length = 150)
  private String callbackReference;

  @Column(name = "payload_hash", nullable = false, length = 128)
  private String payloadHash;

  @Column(name = "processing_status", nullable = false, length = 20)
  private String processingStatus;

  protected BillerCallbackEventEntity() {}

  /** Creates an event entity. Timestamps are filled by the database default. */
  public BillerCallbackEventEntity(
      UUID id,
      UUID billerId,
      UUID paymentId,
      String callbackReference,
      String payloadHash,
      String processingStatus) {
    this.id = id;
    this.billerId = billerId;
    this.paymentId = paymentId;
    this.callbackReference = callbackReference;
    this.payloadHash = payloadHash;
    this.processingStatus = processingStatus;
  }

  public UUID getId() {
    return id;
  }

  public String getCallbackReference() {
    return callbackReference;
  }

  public String getPayloadHash() {
    return payloadHash;
  }

  public String getProcessingStatus() {
    return processingStatus;
  }

  public void setProcessingStatus(String processingStatus) {
    this.processingStatus = processingStatus;
  }
}