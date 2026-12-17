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

  public record BillInquiryRequest(
      @NotNull UUID billerServiceId, @NotNull Map<String, String> inputValues) {}

  public record CreatePaymentRequest(
      @NotNull UUID billerServiceId,
      @NotNull UUID walletId,
      @NotNull @Positive BigDecimal billAmount,
      @NotNull Map<String, String> inputValues) {}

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

  public record PaymentDetailsResponse(
      PaymentResponse payment, java.util.List<PaymentHistoryResponse> history) {}

  public record PaymentHistoryResponse(
      UUID id,
      String fromStatus,
      String toStatus,
      String reason,
      String actor,
      Instant occurredAt) {}

  public record CallbackRequest(
      @NotNull UUID billerId,
      @NotBlank @Size(max = 150) String callbackReference,
      @NotBlank @Size(max = 100) String paymentReference,
      @NotBlank String result,
      @Size(max = 150) String providerReference) {}
}
