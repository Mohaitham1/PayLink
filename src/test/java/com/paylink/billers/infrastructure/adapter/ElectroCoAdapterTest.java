package com.paylink.billers.infrastructure.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.paylink.billers.domain.exception.BillerUnavailableException;
import com.paylink.billers.domain.model.BillerContracts.BillInquiryRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentResult;
import com.paylink.billers.domain.model.BillerContracts.PaymentOutcome;
import com.paylink.billers.infrastructure.http.BillerHttpClient;
import com.paylink.shared.exception.DomainExceptions;
import com.paylink.shared.util.Money;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Adapter tests for ElectroCo (API v2: piasters and signed requests). */
class ElectroCoAdapterTest {

  private final ElectroCoRequestSigner signer = new ElectroCoRequestSigner("test-secret");
  private StubBillerServer server;

  @BeforeEach
  void setUp() throws IOException {
    server = new StubBillerServer();
  }

  @AfterEach
  void tearDown() {
    server.stop();
  }

  private ElectroCoAdapter adapter(long timeoutSeconds) {
    return new ElectroCoAdapter(
        new BillerHttpClient(timeoutSeconds),
        JsonMapper.builder().build(),
        signer,
        server.baseUrl());
  }

  private BillerPaymentRequest paymentRequest() {
    return new BillerPaymentRequest(
        "PL-20261216-000001",
        Money.of(new BigDecimal("350.00")),
        Map.of("meter_number", "12345678"));
  }

  @Test
  void inquiryConvertsPiastersToPounds() {
    server.on(
        "/api/v2/bills", 200, "{\"meter_no\":\"12345678\",\"amount_due_piasters\":35000}");

    var result = adapter(5).inquire(new BillInquiryRequest(Map.of("meter_number", "12345678")));

    assertEquals(new BigDecimal("350.00"), result.amountDue().amount());
    assertEquals(
        signer.sign("GET", "/api/v2/bills?meter_no=12345678", ""), server.lastSignature());
  }

  @Test
  void inquiryForUnknownMeterIsNotFound() {
    server.on("/api/v2/bills", 404, "{\"error\":\"METER_NOT_FOUND\"}");

    assertThrows(
        DomainExceptions.NotFoundRequestException.class,
        () -> adapter(5).inquire(new BillInquiryRequest(Map.of("meter_number", "99999999"))));
  }

  @Test
  void slowInquiryFailsWithBillerUnavailable() {
    server.on("/api/v2/bills", 200, "{\"amount_due_piasters\":35000}", 2500);

    assertThrows(
        BillerUnavailableException.class,
        () -> adapter(1).inquire(new BillInquiryRequest(Map.of("meter_number", "12345678"))));
  }

  @Test
  void paymentSendsPiastersAndAsignature() {
    server.on("/api/v2/payments", 200, "{\"result\":\"PAID\",\"txn_id\":\"EC-1\"}");

    BillerPaymentResult result = adapter(5).pay(paymentRequest());

    assertEquals(PaymentOutcome.CONFIRMED, result.outcome());
    assertEquals(
        signer.sign("POST", "/api/v2/payments", server.lastRequestBody()), server.lastSignature());
    assertEquals(
        true, server.lastRequestBody().contains("\"amount_piasters\":35000"));
  }

  @Test
  void paymentRefusedKeepsReasonCode() {
    server.on(
        "/api/v2/payments", 422, "{\"result\":\"REFUSED\",\"error_code\":\"AMOUNT_MISMATCH\"}");

    BillerPaymentResult result = adapter(5).pay(paymentRequest());

    assertEquals(PaymentOutcome.REFUSED, result.outcome());
    assertEquals("AMOUNT_MISMATCH", result.reasonCode());
  }

  @Test
  void hardCase2SlowBillerMakesThePaymentTimedOut() {
    server.on("/api/v2/payments", 200, "{\"result\":\"PAID\"}", 2500);

    assertEquals(PaymentOutcome.TIMED_OUT, adapter(1).pay(paymentRequest()).outcome());
  }

  @Test
  void rejectedSignatureOnPaymentIsNotArefusal() {
    server.on("/api/v2/payments", 401, "{\"error\":\"INVALID_SIGNATURE\"}");

    assertEquals(PaymentOutcome.TIMED_OUT, adapter(5).pay(paymentRequest()).outcome());
  }

  @Test
  void queryStatusOfUnknownPaymentIsNotFound() {
    server.on("/api/v2/payments/", 404, "{\"error\":\"PAYMENT_NOT_FOUND\"}");

    assertEquals(PaymentOutcome.NOT_FOUND, adapter(5).queryStatus("PL-1").outcome());
  }

  @Test
  void queryStatusOfPaidPaymentIsConfirmedWithSignature() {
    server.on("/api/v2/payments/", 200, "{\"result\":\"PAID\",\"txn_id\":\"EC-PL-1\"}");

    BillerPaymentResult result = adapter(5).queryStatus("PL-1");

    assertEquals(PaymentOutcome.CONFIRMED, result.outcome());
    assertEquals("EC-PL-1", result.billerReference());
    assertEquals(signer.sign("GET", "/api/v2/payments/PL-1", ""), server.lastSignature());
  }
}