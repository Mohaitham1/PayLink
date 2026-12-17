package com.paylink.payments.application;

import com.paylink.accounts.application.port.PaymentWalletPort;
import com.paylink.billercatalog.application.port.BillerCatalogPort;
import com.paylink.billers.application.port.BillerCallbackPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Allows the modular application to start while teammate-owned adapters are being integrated. */
@Configuration
public class PaymentModuleFallbacks {
  @Bean
  @ConditionalOnMissingBean(BillerCatalogPort.class)
  BillerCatalogPort unavailableBillerCatalogPort() {
    return serviceId -> {
      throw new PaymentExceptions.ServiceUnavailable("BILLER_CATALOG_NOT_CONFIGURED");
    };
  }

  @Bean
  @ConditionalOnMissingBean(PaymentWalletPort.class)
  PaymentWalletPort unavailablePaymentWalletPort() {
    return (walletId, ownerId, ownerType) -> {
      throw new PaymentExceptions.ServiceUnavailable("WALLET_PAYMENT_PORT_NOT_CONFIGURED");
    };
  }

  @Bean
  @ConditionalOnMissingBean(BillerCallbackPort.class)
  BillerCallbackPort unavailableBillerCallbackPort() {
    return new BillerCallbackPort() {
      @Override
      public CallbackRegistration register(
          java.util.UUID billerId,
          java.util.UUID paymentId,
          String callbackReference,
          String payloadHash) {
        throw new PaymentExceptions.ServiceUnavailable("BILLER_CALLBACK_PORT_NOT_CONFIGURED");
      }

      @Override
      public void markStatus(java.util.UUID billerId, String callbackReference, String status) {
        throw new PaymentExceptions.ServiceUnavailable("BILLER_CALLBACK_PORT_NOT_CONFIGURED");
      }
    };
  }
}
