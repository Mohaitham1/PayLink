package com.paylink.payments.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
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
import com.paylink.payments.api.dto.PaymentDtos.CreatePaymentRequest;
import com.paylink.payments.infrastructure.persistence.entity.IdempotencyEntity;
import com.paylink.payments.infrastructure.persistence.entity.IdempotencyId;
import com.paylink.payments.infrastructure.persistence.entity.PaymentEntity;
import com.paylink.payments.infrastructure.persistence.repository.IdempotencyJpaRepository;
import com.paylink.payments.infrastructure.persistence.repository.PaymentHistoryJpaRepository;
import com.paylink.payments.infrastructure.persistence.repository.PaymentJpaRepository;
import com.paylink.shared.audit.service.AuditLogService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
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
class PaymentIdempotencyTest {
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
  void sameIdempotencyKeyAndRequestReturnsOriginalPayment() throws Exception {
    PaymentTransactionService service =
        new PaymentTransactionService(
            payments, history, idempotency, billerCatalog, billerCallbacks, walletPort,
            walletService, fees, commissions, fraud, stateMachine, audit, json, jdbc);
    UUID actor = UUID.randomUUID();
    UUID paymentId = UUID.randomUUID();
    CreatePaymentRequest request =
        new CreatePaymentRequest(
            UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("25.00"),
            Map.of("account", "12345"));
    when(json.writeValueAsString(any())).thenReturn("{\"account\":\"12345\"}");
    when(jdbc.queryForObject(contains("sp_getapplock"), eq(Integer.class), any(Object[].class)))
        .thenReturn(0);
    String requestHash =
        hash("PAYMENT|POST:/api/v1/payments|" + request.billerServiceId() + "|"
            + request.walletId() + "|25|{\"account\":\"12345\"}");
    IdempotencyEntity existing =
        new IdempotencyEntity(
            new IdempotencyId("CUSTOMER", actor, "key-12345"), paymentId, requestHash,
            Instant.now(), Instant.now().plusSeconds(3600));
    when(idempotency.findById(any(IdempotencyId.class))).thenReturn(Optional.of(existing));
    when(payments.findById(paymentId))
        .thenReturn(
            Optional.of(
                new PaymentEntity(
                    paymentId, actor, null, request.billerServiceId(), request.walletId(),
                    "PL-TEST", "{}", request.billAmount(), BigDecimal.ZERO,
                    request.billAmount(), "Completed", null, Instant.now())));

    var result = service.preparePayment(request, actor, "CUSTOMER", "key-12345", false);

    assertEquals(paymentId, result.response().id());
    verifyNoInteractions(walletService, fraud);
  }

  private String hash(String value) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }
}
