package com.paylink.payments.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.payments.api.dto.PaymentDtos.CallbackRequest;
import com.paylink.payments.api.dto.PaymentDtos.PaymentResponse;
import com.paylink.payments.application.PaymentService;
import com.paylink.shared.security.service.TokenService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Regression tests for TopUpNet callback HTTP boundary and secret validation. */
@WebMvcTest(PaymentController.class)
@TestPropertySource(properties = "app.billers.topupnet.callback-secret=dev-callback-secret")
class PaymentCallbackControllerTest {

  private static final UUID TOPUPNET_BILLER_ID =
      UUID.fromString("b1000000-0000-0000-0000-000000000003");
  private static final UUID TOPUPNET_SERVICE_ID =
      UUID.fromString("b2000000-0000-0000-0000-000000000003");

  @Autowired private MockMvc mockMvc;

  @MockitoBean private TokenService tokenService;
  @MockitoBean private PaymentService paymentService;

  @Test
  void acceptsJsonCallbackWithValidSecret() throws Exception {
    UUID paymentId = UUID.randomUUID();
    String payload =
        """
        {
          "billerId": "b1000000-0000-0000-0000-000000000003",
          "callbackReference": "CB-PL-20261218-000001",
          "paymentReference": "PL-20261218-000001",
          "result": "SUCCESS",
          "providerReference": "TN-PL-20261218-000001"
        }
        """;

    when(paymentService.processCallback(any(CallbackRequest.class)))
        .thenReturn(
            new PaymentResponse(
                paymentId,
                "PL-20261218-000001",
                "Completed",
                TOPUPNET_SERVICE_ID,
                new BigDecimal("100.00"),
                new BigDecimal("1.50"),
                new BigDecimal("101.50"),
                null,
                Instant.now()));

    mockMvc
        .perform(
            post("/api/v1/payments/callbacks/biller")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Biller-Secret", "dev-callback-secret")
                .content(payload))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.id").value(paymentId.toString()))
        .andExpect(jsonPath("$.data.status").value("Completed"));

    verify(paymentService).processCallback(any(CallbackRequest.class));
  }

  @Test
  void rejectsCallbackWithInvalidSecret() throws Exception {
    String payload =
        """
        {
          "billerId": "%s",
          "callbackReference": "CB-1",
          "paymentReference": "PL-1",
          "result": "SUCCESS",
          "providerReference": "TN-1"
        }
        """
            .formatted(TOPUPNET_BILLER_ID);

    mockMvc
        .perform(
            post("/api/v1/payments/callbacks/biller")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Biller-Secret", "wrong-secret")
                .content(payload))
        .andExpect(status().isUnauthorized());

    verify(paymentService, never()).processCallback(any());
  }

  @Test
  void rejectsOctetStreamCallbackWithoutJsonContentType() throws Exception {
    String payload =
        """
        {
          "billerId": "%s",
          "callbackReference": "CB-2",
          "paymentReference": "PL-2",
          "result": "SUCCESS",
          "providerReference": "TN-2"
        }
        """
            .formatted(TOPUPNET_BILLER_ID);

    mockMvc
        .perform(
            post("/api/v1/payments/callbacks/biller")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header("X-Biller-Secret", "dev-callback-secret")
                .content(payload))
        .andExpect(status().is5xxServerError());

    verify(paymentService, never()).processCallback(any());
  }
}
