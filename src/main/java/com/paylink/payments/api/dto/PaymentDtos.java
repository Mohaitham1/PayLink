package com.paylink.payments.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Request and response DTOs for payment endpoints. */
public final class PaymentDtos {
  private PaymentDtos() {}

  /**
   * Defines BillInquiryRequest for the PayLink module.
   */
  public record BillInquiryRequest(
      @NotNull UUID billerServiceId, @NotNull Map<String, String> inputValues) {}

  /**
   * Defines CreatePaymentRequest for the PayLink module.
   */
  public record CreatePaymentRequest(
      @NotNull UUID billerServiceId,
      @NotNull UUID walletId,
      @NotNull @Positive BigDecimal billAmount,
      @NotNull Map<String, String> inputValues) {}

  /**
   * Defines PaymentResponse for the PayLink module.
   */
  public record PaymentResponse(
      UUID id,
      String reference,
      String status,
      UUID billerServiceId,
      BigDecimal billAmount,
      BigDecimal feeAmount,
      BigDecimal totalAmount,
      String reasonCode,
      Instant createdAt) {}

  /**
   * Defines BillInquiryResponse for the PayLink module.
   */
  public record BillInquiryResponse(
      UUID billerServiceId,
      String serviceName,
      BigDecimal minAmount,
      BigDecimal maxAmount,
      Map<String, String> requiredInputs,
      String status,
      BigDecimal billAmount,
      BigDecimal feeAmount,
      BigDecimal totalAmount,
      boolean payable,
      String billerReference,
      String reasonCode) {}

  /**
   * Defines PaymentDetailsResponse for the PayLink module.
   */
  public record PaymentDetailsResponse(
      PaymentResponse payment, java.util.List<PaymentHistoryResponse> history) {}

  /**
   * Defines PaymentHistoryResponse for the PayLink module.
   */
  public record PaymentHistoryResponse(
      UUID id,
      String fromStatus,
      String toStatus,
      String reason,
      String actor,
      Instant occurredAt) {}

  /**
   * Defines CallbackRequest for the PayLink module.
   */
  public record CallbackRequest(
      @NotNull UUID billerId,
      @NotBlank @Size(max = 150) String callbackReference,
      @NotBlank @Size(max = 100) String paymentReference,
      @NotBlank String result,
      @Size(max = 150) String providerReference) {}
}
