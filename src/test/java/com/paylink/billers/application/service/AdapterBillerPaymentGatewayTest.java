package com.paylink.billers.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.paylink.billercatalog.application.service.BillerCatalogService;
import com.paylink.billers.domain.exception.BillerUnavailableException;
import com.paylink.billers.domain.model.BillerContracts.BillInquiryRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentResult;
import com.paylink.billers.domain.port.BillerAdapter;
import com.paylink.payments.application.BillerPaymentGateway.Outcome;
import com.paylink.payments.application.BillerPaymentGateway.ProviderInquiryResult;
import com.paylink.payments.application.BillerPaymentGateway.ProviderResult;
import com.paylink.shared.exception.DomainExceptions;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for the gateway between Payment Processing and the biller adapters. */
@ExtendWith(MockitoExtension.class)
class AdapterBillerPaymentGatewayTest {

  @Mock private BillerCatalogService catalogService;
  @Mock private BillerAdapterFactory adapterFactory;
  @Mock private BillerAdapter adapter;

  private AdapterBillerPaymentGateway gateway;
  private final UUID serviceId = UUID.randomUUID();
  private final Map<String, String> inputs = Map.of("meter_number", "12345678");

  @BeforeEach
  void setUp() {
    gateway = new AdapterBillerPaymentGateway(catalogService, adapterFactory);
    when(catalogService.findBillerCodeByServiceId(serviceId)).thenReturn("ELECTROCO");
    when(adapterFactory.getAdapter("ELECTROCO")).thenReturn(adapter);
  }

  private ProviderResult pay(BillerPaymentResult adapterResult) {
    when(adapter.pay(any(BillerPaymentRequest.class))).thenReturn(adapterResult);
    return gateway.pay(serviceId, "PL-1", new BigDecimal("350.00"), inputs);
  }

  @Test
  void confirmedPaymentIsApproved() {
    ProviderResult result = pay(BillerPaymentResult.confirmed("EC-1"));

    assertEquals(Outcome.APPROVED, result.outcome());
    assertEquals("EC-1", result.providerReference());
  }

  @Test
  void refusedPaymentIsDeclinedWithTheReasonCode() {
    ProviderResult result = pay(BillerPaymentResult.refused("AMOUNT_ABOVE_BILL"));

    assertEquals(Outcome.DECLINED, result.outcome());
    assertEquals("AMOUNT_ABOVE_BILL", result.reasonCode());
  }

  @Test
  void timedOutPaymentIsUnknownSoTheMoneyStaysHeld() {
    ProviderResult result = pay(BillerPaymentResult.timedOut());

    assertEquals(Outcome.UNKNOWN, result.outcome());
    assertEquals("BILLER_TIMEOUT", result.reasonCode());
  }

  @Test
  void acceptedPendingPaymentIsAccepted() {
    assertEquals(Outcome.ACCEPTED, pay(BillerPaymentResult.acceptedPending("TN-1")).outcome());
  }

  @Test
  void unknownMeterIsDeclinedNotAnError() {
    when(adapter.inquire(any(BillInquiryRequest.class)))
        .thenThrow(new DomainExceptions.NotFoundRequestException("BILL_NOT_FOUND"));

    ProviderInquiryResult result = gateway.inquire(serviceId, inputs);

    assertEquals(Outcome.DECLINED, result.outcome());
    assertEquals("BILL_NOT_FOUND", result.reasonCode());
    assertNull(result.billAmount());
  }

  @Test
  void unavailableBillerGivesUnknownInquiry() {
    when(adapter.inquire(any(BillInquiryRequest.class)))
        .thenThrow(new BillerUnavailableException("down"));

    assertEquals(Outcome.UNKNOWN, gateway.inquire(serviceId, inputs).outcome());
  }
}