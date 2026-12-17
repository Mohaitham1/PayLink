package com.paylink.billers.infrastructure.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.paylink.billers.domain.model.BillerContracts.BillInquiryRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentResult;
import com.paylink.billers.domain.model.BillerContracts.PaymentOutcome;
import com.paylink.billers.infrastructure.http.BillerHttpClient;
import com.paylink.shared.util.Money;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Adapter tests for AquaCo (XML) against a stub HTTP server. */
class AquaCoAdapterTest {

  private StubBillerServer server;

  @BeforeEach
  void setUp() throws IOException {
    server = new StubBillerServer();
  }

  @AfterEach
  void tearDown() {
    server.stop();
  }

  private AquaCoAdapter adapter(long timeoutSeconds) {
    return new AquaCoAdapter(new BillerHttpClient(timeoutSeconds), server.baseUrl());
  }

  private BillerPaymentRequest paymentRequest(String amount) {
    return new BillerPaymentRequest(
        "PL-20261216-000002",
        Money.of(new BigDecimal(amount)),
        Map.of("account_number", "123456"));
  }

  @Test
  void inquiryReadsAmountFromXml() {
    server.on(
        "/aquaco/inquiry",
        200,
        "<InquiryResponse><Status>OK</Status><AmountDue>120.00</AmountDue></InquiryResponse>");

    var result = adapter(5).inquire(new BillInquiryRequest(Map.of("account_number", "123456")));

    assertEquals(new BigDecimal("120.00"), result.amountDue().amount());
  }

  @Test
  void paymentConfirmed() {
    server.on(
        "/aquaco/payment",
        200,
        "<PaymentResponse><Status>PAID</Status><TransactionId>AQ-1</TransactionId>"
            + "</PaymentResponse>");

    BillerPaymentResult result = adapter(5).pay(paymentRequest("120.00"));

    assertEquals(PaymentOutcome.CONFIRMED, result.outcome());
    assertEquals("AQ-1", result.billerReference());
  }

  @Test
  void hardCase3RefusalIsMappedToApayLinkReasonCode() {
    server.on(
        "/aquaco/payment",
        200,
        "<Fault><Code>AQ-201</Code><Message>Amount above bill</Message></Fault>");

    BillerPaymentResult result = adapter(5).pay(paymentRequest("150.00"));

    assertEquals(PaymentOutcome.REFUSED, result.outcome());
    assertEquals("AMOUNT_ABOVE_BILL", result.reasonCode());
  }

  @Test
  void slowPaymentIsTimedOut() {
    server.on(
        "/aquaco/payment", 200, "<PaymentResponse><Status>PAID</Status></PaymentResponse>", 2500);

    assertEquals(PaymentOutcome.TIMED_OUT, adapter(1).pay(paymentRequest("120.00")).outcome());
  }

  @Test
  void queryForUnknownPaymentIsNotFound() {
    server.on(
        "/aquaco/status",
        200,
        "<Fault><Code>AQ-301</Code><Message>Payment not found</Message></Fault>");

    assertEquals(PaymentOutcome.NOT_FOUND, adapter(5).queryStatus("PL-1").outcome());
  }
}