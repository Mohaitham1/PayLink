package com.paylink.payments.application;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/** Port implemented by Person 2's Biller Integration module. */
public interface BillerPaymentGateway {
  default boolean isConfigured() {
    return true;
  }

  ProviderInquiryResult inquire(UUID billerServiceId, Map<String, String> inputValues);

  ProviderResult pay(
      UUID billerServiceId,
      String paymentReference,
      BigDecimal amount,
      Map<String, String> inputValues);

  /**
   * Defines ProviderInquiryResult for the PayLink module.
   */
  record ProviderInquiryResult(
      Outcome outcome, BigDecimal billAmount, String providerReference, String reasonCode) {}

  /**
   * Defines ProviderResult for the PayLink module.
   */
  record ProviderResult(Outcome outcome, String providerReference, String reasonCode) {}

  /**
   * Defines Outcome for the PayLink module.
   */
  enum Outcome {
    APPROVED,
    ACCEPTED,
    DECLINED,
    UNKNOWN
  }
}
