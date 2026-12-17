package com.paylink.billers.infrastructure.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paylink.billers.domain.model.BillerContracts.BillInquiryRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerCallback;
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

/** Adapter tests for TopUpNet (asynchronous REST) against a stub HTTP server. */
class TopUpNetAdapterTest {

  private static final String CALLBACK_URL = "http://paylink/callback";

  private StubBillerServer server;

  @BeforeEach
  void setUp() throws IOException {
    server = new StubBillerServer();
  }

  @AfterEach
  void tearDown() {
    server.stop();
  }

  private TopUpNetAdapter adapter(long timeoutSeconds) {
    return new TopUpNetAdapter(
        new BillerHttpClient(timeoutSeconds),
        JsonMapper.builder().build(),
        server.baseUrl(),
        CALLBACK_URL);
  }

  private BillerPaymentRequest paymentRequest() {
    return new BillerPaymentRequest(
        "PL-20261216-000003",
        Money.of(new BigDecimal("100.00")),
        Map.of("phone_number", "01000000000"));
  }

  @Test
  void acceptedPaymentStaysPendingAndSendsTheCallbackUrl() {
    server.on("/api/topups", 202, "{\"status\":\"ACCEPTED\",\"topupId\":\"TN-1\"}");

    BillerPaymentResult result = adapter(5).pay(paymentRequest());

    assertEquals(PaymentOutcome.ACCEPTED_PENDING, result.outcome());
    assertTrue(server.lastRequestBody().contains(CALLBACK_URL));
  }

  @Test
  void invalidNumberIsRefused() {
    server.on("/api/topups", 422, "{\"status\":\"REFUSED\",\"errorCode\":\"INVALID_NUMBER\"}");

    BillerPaymentResult result = adapter(5).pay(paymentRequest());

    assertEquals(PaymentOutcome.REFUSED, result.outcome());
    assertEquals("INVALID_NUMBER", result.reasonCode());
  }

  @Test
  void slowAcceptIsTimedOut() {
    server.on("/api/topups", 202, "{\"status\":\"ACCEPTED\"}", 2500);

    assertEquals(PaymentOutcome.TIMED_OUT, adapter(1).pay(paymentRequest()).outcome());
  }

  @Test
  void queryMapsPendingAndSuccess() {
    server.on("/api/topups/PL-PENDING", 200, "{\"status\":\"PENDING\"}");
    server.on("/api/topups/PL-OK", 200, "{\"status\":\"SUCCESS\"}");

    assertEquals(PaymentOutcome.ACCEPTED_PENDING, adapter(5).queryStatus("PL-PENDING").outcome());
    assertEquals(PaymentOutcome.CONFIRMED, adapter(5).queryStatus("PL-OK").outcome());
  }

  @Test
  void parsesSuccessAndFailedCallbacks() {
    BillerCallback success =
        adapter(5).parseCallback("{\"reference\":\"PL-1\",\"status\":\"SUCCESS\"}");
    BillerCallback failed =
        adapter(5)
            .parseCallback(
                "{\"reference\":\"PL-1\",\"status\":\"FAILED\",\"errorCode\":\"OPERATOR_REJECTED\"}"
            );

    assertTrue(success.success());
    assertFalse(failed.success());
    assertEquals("OPERATOR_REJECTED", failed.reasonCode());
  }

  @Test
  void invalidCallbackIsRejected() {
    assertThrows(
        DomainExceptions.BadRequestException.class, () -> adapter(5).parseCallback("not json"));
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> adapter(5).parseCallback("{\"reference\":\"PL-1\",\"status\":\"MAYBE\"}"));
  }

  @Test
  void topUpNetHasNoInquiry() {
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> adapter(5).inquire(new BillInquiryRequest(Map.of())));
  }
}