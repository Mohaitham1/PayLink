package com.paylink.payments.application;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Supplies a safe fallback until Person 2 registers the real adapter-backed gateway bean. */
@Configuration
public class UnavailableBillerPaymentGateway {
  @Bean
  @ConditionalOnMissingBean(BillerPaymentGateway.class)
  BillerPaymentGateway fallbackBillerPaymentGateway() {
    return new BillerPaymentGateway() {
      @Override
      public boolean isConfigured() {
        return false;
      }

      @Override
      public ProviderInquiryResult inquire(UUID serviceId, Map<String, String> values) {
        return new ProviderInquiryResult(Outcome.UNKNOWN, null, null,
            "BILLER_ADAPTER_NOT_CONFIGURED");
      }

      @Override
      public ProviderResult pay(UUID serviceId, String reference, BigDecimal amount,
          Map<String, String> values) {
        return new ProviderResult(Outcome.UNKNOWN, null, "BILLER_ADAPTER_NOT_CONFIGURED");
      }
    };
  }
}
