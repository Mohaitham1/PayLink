package com.paylink.payments.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

import com.paylink.billercatalog.application.port.BillerCatalogPort;
import com.paylink.fees.application.service.FeeCalculator;
import com.paylink.payments.api.dto.PaymentDtos.CreatePaymentRequest;
import com.paylink.payments.api.dto.PaymentDtos.PaymentResponse;
import com.paylink.payments.domain.model.PaymentStatus;
import com.paylink.payments.infrastructure.persistence.repository.PaymentHistoryJpaRepository;
import com.paylink.payments.infrastructure.persistence.repository.PaymentJpaRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentOrchestrationTest {
  @Mock private PaymentTransactionService transactions;
  @Mock private PaymentJpaRepository payments;
  @Mock private PaymentHistoryJpaRepository history;
  @Mock private BillerCatalogPort billerCatalog;
  @Mock private FeeCalculator fees;
  @Mock private BillerPaymentGateway biller;

  @Test
  void walletTransactionCommitsBeforeProviderCallAndProviderResponseIsFinalized() {
    PaymentService service =
        new PaymentService(transactions, payments, history, billerCatalog, fees, biller);
    UUID paymentId = UUID.randomUUID();
    UUID serviceId = UUID.randomUUID();
    UUID actorId = UUID.randomUUID();
    UUID walletId = UUID.randomUUID();
    BigDecimal amount = new BigDecimal("350.00");
    PaymentResponse preparedResponse =
        new PaymentResponse(
            paymentId, "PL-20261216-123456", "SentToBiller", serviceId, amount,
            new BigDecimal("2.50"), new BigDecimal("352.50"), null, Instant.now());
    PaymentResponse completedResponse =
        new PaymentResponse(
            paymentId, "PL-20261216-123456", PaymentStatus.COMPLETED.databaseValue(), serviceId,
            amount, new BigDecimal("2.50"), new BigDecimal("352.50"), null, Instant.now());
    PaymentTransactionService.PreparedPayment prepared =
        PaymentTransactionService.PreparedPayment.ready(
            paymentId, serviceId, preparedResponse.reference(), amount,
            Map.of("meter_number", "12345678"), preparedResponse);
    BillerPaymentGateway.ProviderResult approved =
        new BillerPaymentGateway.ProviderResult(
            BillerPaymentGateway.Outcome.APPROVED, "provider-123", null);
    when(biller.isConfigured()).thenReturn(true);
    when(
            transactions.preparePayment(
                any(), eq(actorId), eq("CUSTOMER"), eq("payment-key-001"), eq(true)))
        .thenReturn(prepared);
    when(biller.pay(eq(serviceId), eq(preparedResponse.reference()), eq(amount), any()))
        .thenReturn(approved);
    when(transactions.finalizeProviderResponse(paymentId, approved)).thenReturn(completedResponse);

    CreatePaymentRequest request =
        new CreatePaymentRequest(
            serviceId, walletId, amount, Map.of("meter_number", "12345678"));
    PaymentResponse result =
        service.createPayment(request, actorId, "CUSTOMER", "payment-key-001");

    assertEquals(PaymentStatus.COMPLETED.databaseValue(), result.status());
    InOrder order = inOrder(transactions, biller);
    order.verify(biller).isConfigured();
    order.verify(transactions)
        .preparePayment(request, actorId, "CUSTOMER", "payment-key-001", true);
    order.verify(biller)
        .pay(serviceId, preparedResponse.reference(), amount, Map.of("meter_number", "12345678"));
    order.verify(transactions).finalizeProviderResponse(paymentId, approved);
  }

  @Test
  void providerTimeoutLeavesPaymentUnknownForLaterConfirmation() {
    PaymentService service =
        new PaymentService(transactions, payments, history, billerCatalog, fees, biller);
    UUID paymentId = UUID.randomUUID();
    UUID serviceId = UUID.randomUUID();
    UUID actorId = UUID.randomUUID();
    BigDecimal amount = new BigDecimal("350.00");
    PaymentResponse preparedResponse =
        new PaymentResponse(
            paymentId, "PL-20261216-654321", "SentToBiller", serviceId, amount,
            new BigDecimal("2.50"), new BigDecimal("352.50"), null, Instant.now());
    PaymentResponse unknownResponse =
        new PaymentResponse(
            paymentId, "PL-20261216-654321", PaymentStatus.UNKNOWN.databaseValue(), serviceId,
            amount, new BigDecimal("2.50"), new BigDecimal("352.50"),
            "BILLER_OUTCOME_UNKNOWN", Instant.now());
    PaymentTransactionService.PreparedPayment prepared =
        PaymentTransactionService.PreparedPayment.ready(
            paymentId, serviceId, preparedResponse.reference(), amount,
            Map.of("meter_number", "12345678"), preparedResponse);
    when(biller.isConfigured()).thenReturn(true);
    when(
            transactions.preparePayment(
                any(), eq(actorId), eq("CUSTOMER"), eq("payment-key-002"), eq(true)))
        .thenReturn(prepared);
    when(biller.pay(eq(serviceId), eq(preparedResponse.reference()), eq(amount), any()))
        .thenThrow(new IllegalStateException("provider timeout"));
    when(transactions.finalizeProviderResponse(
            eq(paymentId),
            org.mockito.ArgumentMatchers.argThat(
                result -> result.outcome() == BillerPaymentGateway.Outcome.UNKNOWN)))
        .thenReturn(unknownResponse);

    PaymentResponse result =
        service.createPayment(
            new CreatePaymentRequest(
                serviceId, UUID.randomUUID(), amount, Map.of("meter_number", "12345678")),
            actorId,
            "CUSTOMER",
            "payment-key-002");

    assertEquals(PaymentStatus.UNKNOWN.databaseValue(), result.status());
  }

}
