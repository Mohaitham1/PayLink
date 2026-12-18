package com.paylink.payments.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.accounts.application.port.PaymentWalletPort;
import com.paylink.accounts.application.service.WalletService;
import com.paylink.billercatalog.application.port.BillerCatalogPort;
import com.paylink.billers.application.port.BillerCallbackPort;
import com.paylink.fees.application.service.CommissionService;
import com.paylink.fees.application.service.FeeCalculator;
import com.paylink.fraud.application.FraudCheckService;
import com.paylink.fraud.application.FraudDecision;
import com.paylink.payments.api.dto.PaymentDtos.CallbackRequest;
import com.paylink.payments.api.dto.PaymentDtos.CreatePaymentRequest;
import com.paylink.payments.application.event.PaymentOutcomeEvent;
import com.paylink.payments.application.port.PaymentEventPublisher;
import com.paylink.payments.infrastructure.persistence.entity.PaymentEntity;
import com.paylink.payments.infrastructure.persistence.repository.IdempotencyJpaRepository;
import com.paylink.payments.infrastructure.persistence.repository.PaymentHistoryJpaRepository;
import com.paylink.payments.infrastructure.persistence.repository.PaymentJpaRepository;
import com.paylink.shared.audit.service.AuditLogService;
import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

/** Unit tests verifying payment outcome event emission on completion and failure. */
@ExtendWith(MockitoExtension.class)
class PaymentEventEmissionTest {

  @Mock private PaymentJpaRepository payments;
  @Mock private PaymentHistoryJpaRepository history;
  @Mock private IdempotencyJpaRepository idempotency;
  @Mock private BillerCatalogPort billerCatalog;
  @Mock private BillerCallbackPort billerCallbacks;
  @Mock private PaymentWalletPort walletPort;
  @Mock private WalletService walletService;
  @Mock private FeeCalculator fees;
  @Mock private CommissionService commissions;
  @Mock private FraudCheckService fraud;
  @Mock private AuditLogService audit;
  @Mock private JdbcTemplate jdbc;
  @Mock private PaymentEventPublisher eventPublisher;

  private PaymentTransactionService service;

  @BeforeEach
  void setUp() {
    service =
        new PaymentTransactionService(
            payments,
            history,
            idempotency,
            billerCatalog,
            billerCallbacks,
            walletPort,
            walletService,
            fees,
            commissions,
            fraud,
            new PaymentStateMachine(),
            audit,
            JsonMapper.builder().build(),
            jdbc,
            eventPublisher);
  }

  @Test
  void finalizeProviderResponseEmitsCompletedEventOnlyWhenApproved() {
    UUID paymentId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();
    UUID serviceId = UUID.randomUUID();
    PaymentEntity payment =
        new PaymentEntity(
            paymentId,
            customerId,
            null,
            serviceId,
            UUID.randomUUID(),
            "PL-20261218-111111",
            "{}",
            new BigDecimal("350.00"),
            new BigDecimal("2.50"),
            new BigDecimal("352.50"),
            "SentToBiller",
            null,
            Instant.now());

    when(payments.findByIdForUpdate(paymentId)).thenReturn(Optional.of(payment));
    when(billerCatalog.findBillerNameByServiceId(serviceId)).thenReturn(Optional.of("ElectroCo"));

    service.finalizeProviderResponse(
        paymentId,
        new BillerPaymentGateway.ProviderResult(
            BillerPaymentGateway.Outcome.APPROVED, "EC-111111", null));

    ArgumentCaptor<PaymentOutcomeEvent> captor = ArgumentCaptor.forClass(PaymentOutcomeEvent.class);
    verify(eventPublisher).publish(captor.capture());
    PaymentOutcomeEvent event = captor.getValue();
    assertEquals(PaymentOutcomeEvent.TYPE_COMPLETED, event.eventType());
    assertEquals(1, event.schemaVersion());
    assertEquals(paymentId, event.paymentId());
    assertEquals(customerId, event.customerId());
    assertEquals("PL-20261218-111111", event.paymentReference());
    assertEquals(new BigDecimal("352.50"), event.totalAmount());
    assertEquals("ElectroCo", event.billerName());
    assertNull(event.failureReason());
  }

  @Test
  void finalizeProviderResponseEmitsFailedEventWhenDeclinedAndNoneWhenUnknownOrAccepted() {
    UUID paymentId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();
    UUID serviceId = UUID.randomUUID();
    PaymentEntity declinedPayment =
        new PaymentEntity(
            paymentId,
            customerId,
            null,
            serviceId,
            UUID.randomUUID(),
            "PL-20261218-222222",
            "{}",
            new BigDecimal("120.00"),
            new BigDecimal("2.50"),
            new BigDecimal("122.50"),
            "SentToBiller",
            null,
            Instant.now());

    when(payments.findByIdForUpdate(paymentId)).thenReturn(Optional.of(declinedPayment));
    when(billerCatalog.findBillerNameByServiceId(serviceId)).thenReturn(Optional.of("AquaCo"));

    service.finalizeProviderResponse(
        paymentId,
        new BillerPaymentGateway.ProviderResult(
            BillerPaymentGateway.Outcome.DECLINED, null, "AMOUNT_ABOVE_BILL"));

    ArgumentCaptor<PaymentOutcomeEvent> captor = ArgumentCaptor.forClass(PaymentOutcomeEvent.class);
    verify(eventPublisher).publish(captor.capture());
    PaymentOutcomeEvent event = captor.getValue();
    assertEquals(PaymentOutcomeEvent.TYPE_FAILED, event.eventType());
    assertEquals("AMOUNT_ABOVE_BILL", event.failureReason());
    assertEquals("AquaCo", event.billerName());

    // Unknown and Accepted must not emit completion/failure events.
    PaymentEntity acceptedPayment =
        new PaymentEntity(
            UUID.randomUUID(),
            customerId,
            null,
            serviceId,
            UUID.randomUUID(),
            "PL-20261218-333333",
            "{}",
            new BigDecimal("100.00"),
            new BigDecimal("1.50"),
            new BigDecimal("101.50"),
            "SentToBiller",
            null,
            Instant.now());
    when(payments.findByIdForUpdate(acceptedPayment.getId()))
        .thenReturn(Optional.of(acceptedPayment));
    service.finalizeProviderResponse(
        acceptedPayment.getId(),
        new BillerPaymentGateway.ProviderResult(
            BillerPaymentGateway.Outcome.ACCEPTED, "TN-333", null));
    service.finalizeProviderResponse(
        acceptedPayment.getId(),
        new BillerPaymentGateway.ProviderResult(
            BillerPaymentGateway.Outcome.UNKNOWN, null, "BILLER_TIMEOUT"));

    // Still only the single event from the declined payment above.
    verify(eventPublisher).publish(any());
  }

  @Test
  void preparePaymentDoesNotEmitEventsForIntermediateOrRejectedStates() {
    UUID actorId = UUID.randomUUID();
    UUID serviceId = UUID.randomUUID();
    UUID walletId = UUID.randomUUID();

    when(jdbc.queryForObject(any(), eq(Integer.class), any(Object[].class))).thenReturn(0);
    when(idempotency.findById(any())).thenReturn(Optional.empty());
    when(billerCatalog.getService(serviceId))
        .thenReturn(
            new BillerCatalogPort.BillerServiceDetails(
                serviceId,
                UUID.randomUUID(),
                "Electricity",
                new BigDecimal("5.00"),
                new BigDecimal("10000.00"),
                true,
                Map.of("meter_number", "^[0-9]{6,12}$")));
    when(walletPort.verifyOwnerAndGetVerificationLevel(walletId, actorId, "CUSTOMER"))
        .thenReturn("BASIC");
    when(fees.calculateFee(any(), any())).thenReturn(Money.of(new BigDecimal("2.50")));
    when(fraud.evaluate(any())).thenReturn(FraudDecision.approve());

    service.preparePayment(
        new CreatePaymentRequest(
            serviceId, walletId, new BigDecimal("50.00"), Map.of("meter_number", "12345678")),
        actorId,
        "CUSTOMER",
        "key-12345678",
        true);

    verify(eventPublisher, never()).publish(any());
  }

  @Test
  void duplicateOrLateCallbacksDoNotEmitDuplicateEvents() {
    UUID paymentId = UUID.randomUUID();
    UUID billerId = UUID.randomUUID();
    UUID serviceId = UUID.randomUUID();
    PaymentEntity completedPayment =
        new PaymentEntity(
            paymentId,
            UUID.randomUUID(),
            null,
            serviceId,
            UUID.randomUUID(),
            "PL-20261218-444444",
            "{}",
            new BigDecimal("100.00"),
            new BigDecimal("1.50"),
            new BigDecimal("101.50"),
            "Completed",
            null,
            Instant.now());

    when(payments.findByReferenceForUpdate("PL-20261218-444444"))
        .thenReturn(Optional.of(completedPayment));
    when(billerCatalog.getService(serviceId))
        .thenReturn(
            new BillerCatalogPort.BillerServiceDetails(
                serviceId,
                billerId,
                "Mobile",
                new BigDecimal("5.00"),
                new BigDecimal("10000.00"),
                true,
                Map.of()));
    when(billerCallbacks.register(any(), any(), any(), any()))
        .thenReturn(
            new BillerCallbackPort.CallbackRegistration(
                BillerCallbackPort.RegistrationStatus.REGISTERED));

    service.processCallback(
        new CallbackRequest(billerId, "CB-444", "PL-20261218-444444", "SUCCESS", "TN-444"));

    verify(eventPublisher, never()).publish(any());
  }
}
