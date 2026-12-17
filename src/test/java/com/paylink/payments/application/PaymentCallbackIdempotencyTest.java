package com.paylink.payments.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.paylink.accounts.application.port.PaymentWalletPort;
import com.paylink.accounts.application.service.WalletService;
import com.paylink.billercatalog.application.port.BillerCatalogPort;
import com.paylink.billers.application.port.BillerCallbackPort;
import com.paylink.fees.application.service.CommissionService;
import com.paylink.fees.application.service.FeeCalculator;
import com.paylink.fraud.application.FraudCheckService;
import com.paylink.payments.api.dto.PaymentDtos.CallbackRequest;
import com.paylink.payments.infrastructure.persistence.entity.PaymentEntity;
import com.paylink.payments.infrastructure.persistence.repository.IdempotencyJpaRepository;
import com.paylink.payments.infrastructure.persistence.repository.PaymentHistoryJpaRepository;
import com.paylink.payments.infrastructure.persistence.repository.PaymentJpaRepository;
import com.paylink.shared.audit.service.AuditLogService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class PaymentCallbackIdempotencyTest {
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
  @Mock private PaymentStateMachine stateMachine;
  @Mock private AuditLogService audit;
  @Mock private JsonMapper json;
  @Mock private JdbcTemplate jdbc;

  @Test
  void duplicateCallbackWithSamePayloadDoesNotCaptureWalletTwice() {
    PaymentTransactionService service =
        new PaymentTransactionService(
            payments, history, idempotency, billerCatalog, billerCallbacks, walletPort,
            walletService, fees, commissions, fraud, stateMachine, audit, json, jdbc);
    UUID paymentId = UUID.randomUUID();
    UUID billerId = UUID.randomUUID();
    UUID serviceId = UUID.randomUUID();
    PaymentEntity payment =
        new PaymentEntity(
            paymentId, UUID.randomUUID(), null, serviceId, UUID.randomUUID(), "PL-CALLBACK", "{}",
            new BigDecimal("20.00"), BigDecimal.ZERO, new BigDecimal("20.00"), "Unknown",
            "BILLER_TIMEOUT", Instant.now());
    CallbackRequest callback =
        new CallbackRequest(billerId, "callback-123", "PL-CALLBACK", "APPROVED", "provider-1");
    when(payments.findByReferenceForUpdate("PL-CALLBACK")).thenReturn(Optional.of(payment));
    when(billerCatalog.getService(serviceId))
        .thenReturn(
            new BillerCatalogPort.BillerServiceDetails(
                serviceId, billerId, "Electricity", new BigDecimal("5.00"),
                new BigDecimal("10000.00"), true, Map.of()));
    when(billerCallbacks.register(
            eq(billerId), eq(paymentId), eq("callback-123"), any(String.class)))
        .thenReturn(
            new BillerCallbackPort.CallbackRegistration(
                BillerCallbackPort.RegistrationStatus.DUPLICATE));

    var result = service.processCallback(callback);

    assertEquals(paymentId, result.id());
    verifyNoInteractions(walletService, commissions);
  }
}
