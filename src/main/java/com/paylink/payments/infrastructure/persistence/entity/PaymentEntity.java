package com.paylink.payments.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Defines PaymentEntity for the PayLink module.
 */
@Entity
@Table(name = "PAYMENTS")
public class PaymentEntity {
  @Id @Column(name = "id", nullable = false) private UUID id;

  @Column(name = "customer_id")
  private UUID customerId;

  @Column(name = "agent_id")
  private UUID agentId;

  @Column(name = "biller_service_id", nullable = false)
  private UUID billerServiceId;

  @Column(name = "payer_wallet_id", nullable = false)
  private UUID payerWalletId;

  @Column(name = "reference", nullable = false, length = 100)
  private String reference;

  @Column(name = "biller_reference", length = 150)
  private String billerReference;

  @Column(name = "input_values", nullable = false, columnDefinition = "nvarchar(max)")
  private String inputValues;

  @Column(name = "bill_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal billAmount;

  @Column(name = "fee_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal feeAmount;

  @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal totalAmount;

  @Column(name = "status", nullable = false, length = 30)
  private String status;

  @Column(name = "reason_code", length = 100)
  private String reasonCode;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @JdbcTypeCode(SqlTypes.TIMESTAMP)
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected PaymentEntity() {}

  /**
   * Executes the PaymentEntity operation.
   */
  public PaymentEntity(
      UUID id,
      UUID customerId,
      UUID agentId,
      UUID serviceId,
      UUID walletId,
      String reference,
      String inputValues,
      BigDecimal billAmount,
      BigDecimal feeAmount,
      BigDecimal totalAmount,
      String status,
      String reasonCode,
      Instant now) {
    this.id = id;
    this.customerId = customerId;
    this.agentId = agentId;
    this.billerServiceId = serviceId;
    this.payerWalletId = walletId;
    this.reference = reference;
    this.inputValues = inputValues;
    this.billAmount = billAmount;
    this.feeAmount = feeAmount;
    this.totalAmount = totalAmount;
    this.status = status;
    this.reasonCode = reasonCode;
    this.createdAt = now;
    this.updatedAt = now;
  }

  public UUID getId() {
    return id;
  }

  public UUID getCustomerId() {
    return customerId;
  }

  public UUID getAgentId() {
    return agentId;
  }

  public UUID getBillerServiceId() {
    return billerServiceId;
  }

  public UUID getPayerWalletId() {
    return payerWalletId;
  }

  public String getReference() {
    return reference;
  }

  public String getBillerReference() {
    return billerReference;
  }

  public void setBillerReference(String value) {
    billerReference = value;
  }

  public String getInputValues() {
    return inputValues;
  }

  public BigDecimal getBillAmount() {
    return billAmount;
  }

  public BigDecimal getFeeAmount() {
    return feeAmount;
  }

  public BigDecimal getTotalAmount() {
    return totalAmount;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String value) {
    status = value;
  }

  public String getReasonCode() {
    return reasonCode;
  }

  public void setReasonCode(String value) {
    reasonCode = value;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void touch() {
    updatedAt = Instant.now();
  }
}
