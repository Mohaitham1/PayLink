package com.paylink.payments.application;

import com.paylink.accounts.application.port.PaymentWalletPort;
import com.paylink.accounts.application.service.WalletService;
import com.paylink.billercatalog.application.port.BillerCatalogPort;
import com.paylink.billers.application.port.BillerCallbackPort;
import com.paylink.fees.application.service.CommissionService;
import com.paylink.fees.application.service.FeeCalculator;
import com.paylink.fraud.application.FraudCheckContext;
import com.paylink.fraud.application.FraudCheckService;
import com.paylink.fraud.application.FraudDecision;
import com.paylink.payments.api.dto.PaymentDtos.CallbackRequest;
import com.paylink.payments.api.dto.PaymentDtos.CreatePaymentRequest;
import com.paylink.payments.api.dto.PaymentDtos.PaymentResponse;
import com.paylink.payments.application.event.PaymentOutcomeEvent;
import com.paylink.payments.application.port.PaymentEventPublisher;
import com.paylink.payments.domain.model.PaymentStatus;
import com.paylink.payments.infrastructure.persistence.entity.IdempotencyEntity;
import com.paylink.payments.infrastructure.persistence.entity.IdempotencyId;
import com.paylink.payments.infrastructure.persistence.entity.PaymentEntity;
import com.paylink.payments.infrastructure.persistence.entity.PaymentHistoryEntity;
import com.paylink.payments.infrastructure.persistence.repository.IdempotencyJpaRepository;
import com.paylink.payments.infrastructure.persistence.repository.PaymentHistoryJpaRepository;
import com.paylink.payments.infrastructure.persistence.repository.PaymentJpaRepository;
import com.paylink.shared.audit.service.AuditLogService;
import com.paylink.shared.exception.DomainExceptions;
import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Transactional payment writes. Provider network calls are deliberately outside these methods. */
@Service
public class PaymentTransactionService {
  private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");
  private static final BigDecimal GLOBAL_MINIMUM = new BigDecimal("5.00");
  private static final BigDecimal GLOBAL_MAXIMUM = new BigDecimal("10000.00");
  private static final Logger log = LoggerFactory.getLogger(PaymentTransactionService.class);

  private final PaymentJpaRepository payments;
  private final PaymentHistoryJpaRepository history;
  private final IdempotencyJpaRepository idempotency;
  private final BillerCatalogPort billerCatalog;
  private final BillerCallbackPort billerCallbacks;
  private final PaymentWalletPort walletPort;
  private final WalletService walletService;
  private final FeeCalculator fees;
  private final CommissionService commissions;
  private final FraudCheckService fraud;
  private final PaymentStateMachine stateMachine;
  private final AuditLogService audit;
  private final JsonMapper json;
  private final JdbcTemplate jdbc;
  private final PaymentEventPublisher eventPublisher;

  /**
   * Executes the PaymentTransactionService operation without external event publishing.
   */
  public PaymentTransactionService(
      PaymentJpaRepository payments,
      PaymentHistoryJpaRepository history,
      IdempotencyJpaRepository idempotency,
      BillerCatalogPort billerCatalog,
      BillerCallbackPort billerCallbacks,
      PaymentWalletPort walletPort,
      WalletService walletService,
      FeeCalculator fees,
      CommissionService commissions,
      FraudCheckService fraud,
      PaymentStateMachine stateMachine,
      AuditLogService audit,
      JsonMapper json,
      JdbcTemplate jdbc) {
    this(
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
        stateMachine,
        audit,
        json,
        jdbc,
        event -> {});
  }

  /**
   * Executes the PaymentTransactionService operation.
   */
  @Autowired
  public PaymentTransactionService(
      PaymentJpaRepository payments,
      PaymentHistoryJpaRepository history,
      IdempotencyJpaRepository idempotency,
      BillerCatalogPort billerCatalog,
      BillerCallbackPort billerCallbacks,
      PaymentWalletPort walletPort,
      WalletService walletService,
      FeeCalculator fees,
      CommissionService commissions,
      FraudCheckService fraud,
      PaymentStateMachine stateMachine,
      AuditLogService audit,
      JsonMapper json,
      JdbcTemplate jdbc,
      PaymentEventPublisher eventPublisher) {
    this.payments = payments;
    this.history = history;
    this.idempotency = idempotency;
    this.billerCatalog = billerCatalog;
    this.billerCallbacks = billerCallbacks;
    this.walletPort = walletPort;
    this.walletService = walletService;
    this.fees = fees;
    this.commissions = commissions;
    this.fraud = fraud;
    this.stateMachine = stateMachine;
    this.audit = audit;
    this.json = json;
    this.jdbc = jdbc;
    this.eventPublisher = eventPublisher == null ? event -> {} : eventPublisher;
  }

  /** Creates the payment, checks fraud, and commits the wallet hold before returning. */
  @Transactional
  public PreparedPayment preparePayment(
      CreatePaymentRequest request,
      UUID actorId,
      String role,
      String idempotencyKey,
      boolean billerConfigured) {
    String normalizedKey = idempotencyKey == null ? null : idempotencyKey.trim();
    if (normalizedKey == null || normalizedKey.length() < 8 || normalizedKey.length() > 64) {
      throw new DomainExceptions.BadRequestException(
          "Idempotency-Key is required and must contain 8 to 64 characters");
    }

    String ownerType = role.toUpperCase();
    if (!ownerType.equals("CUSTOMER") && !ownerType.equals("AGENT")) {
      throw new DomainExceptions.ForbiddenRequestException(
          "Only customers and agents can create payments");
    }

    IdempotencyId key = new IdempotencyId(ownerType, actorId, normalizedKey);
    lockIdempotencyKey(ownerType, actorId, normalizedKey);
    String requestHash = hash(request);
    var previous = idempotency.findById(key);
    if (previous.isPresent()) {
      if (previous.get().getExpiresAt().isAfter(Instant.now())) {
        if (!previous.get().getRequestHash().equals(requestHash)) {
          throw new DomainExceptions.ConflictRequestException(
              "IDEMPOTENCY_KEY_REUSED: key was used with a different request");
        }
        PaymentEntity existing = payments.findById(previous.get().getPaymentId()).orElseThrow();
        return PreparedPayment.replay(toResponse(existing));
      }
      idempotency.delete(previous.get());
      idempotency.flush();
    }
    if (!billerConfigured) {
      throw new PaymentExceptions.ServiceUnavailable("BILLER_ADAPTER_NOT_CONFIGURED");
    }

    BillerCatalogPort.BillerServiceDetails service = getService(request.billerServiceId());
    if (request.billAmount().scale() > 2 || request.billAmount().signum() <= 0) {
      throw new DomainExceptions.BadRequestException(
          "Bill amount must be positive and have at most two decimal places");
    }
    validateInputs(service, request.inputValues());
    final String verificationLevel =
        walletPort.verifyOwnerAndGetVerificationLevel(request.walletId(), actorId, ownerType);

    Money billAmount = Money.of(request.billAmount());
    BigDecimal fee = fees.calculateFee(request.billerServiceId(), billAmount).amount();
    BigDecimal total = request.billAmount().add(fee);
    UUID paymentId = UUID.randomUUID();
    String reference = generateReference();
    Instant now = Instant.now();
    String inputJson;
    try {
      inputJson = json.writeValueAsString(new TreeMap<>(request.inputValues()));
    } catch (Exception exception) {
      throw new DomainExceptions.BadRequestException(
          "Input values could not be serialized", exception);
    }

    PaymentEntity payment =
        new PaymentEntity(
            paymentId,
            ownerType.equals("CUSTOMER") ? actorId : null,
            ownerType.equals("AGENT") ? actorId : null,
            request.billerServiceId(),
            request.walletId(),
            reference,
            inputJson,
            request.billAmount(),
            fee,
            total,
            PaymentStatus.INITIATED.databaseValue(),
            null,
            now);
    payments.saveAndFlush(payment);
    try {
      idempotency.saveAndFlush(
          new IdempotencyEntity(
              key, paymentId, requestHash, now, now.plus(24, ChronoUnit.HOURS)));
    } catch (DataIntegrityViolationException exception) {
      throw new DomainExceptions.ConflictRequestException(
          "IDEMPOTENCY_KEY_REUSED: request is already being processed; retry with the same key",
          exception);
    }

    String actor = actorId + "|" + ownerType;
    addHistory(payment, null, PaymentStatus.INITIATED, "Payment created", actor);
    BigDecimal dailyLimit = dailyLimit(ownerType, verificationLevel);
    FraudDecision decision =
        fraud.evaluate(
            new FraudCheckContext(
                ownerType,
                actorId,
                request.billAmount(),
                dailyLimit,
                allowedMinimum(service),
                allowedMaximum(service)));
    if (!decision.approved()) {
      transition(payment, PaymentStatus.REJECTED, decision.reasonCode(), decision.message(), actor);
      return PreparedPayment.rejected(toResponse(payment));
    }

    try {
      walletService.placeHold(request.walletId(), paymentId, total, actor);
    } catch (DomainExceptions.BadRequestException exception) {
      transition(
          payment,
          PaymentStatus.REJECTED,
          "INSUFFICIENT_FUNDS",
          "Available wallet balance is insufficient",
          actor);
      return PreparedPayment.rejected(toResponse(payment));
    }

    transition(payment, PaymentStatus.FUNDS_HELD, null, "Funds held", actor);
    transition(
        payment,
        PaymentStatus.SENT_TO_BILLER,
        null,
        "Payment sent to biller",
        "SYSTEM|PAYMENTS");
    audit.record(
        actor,
        "PAYMENT_CREATED",
        "PAYMENT",
        paymentId,
        total,
        "PAYMENT_CREATE",
        null,
        null);
    return PreparedPayment.ready(
        paymentId, service.id(), reference, request.billAmount(), request.inputValues(),
        toResponse(payment));
  }

  /** Applies a provider response in a new transaction after the provider call has returned. */
  @Transactional
  public PaymentResponse finalizeProviderResponse(
      UUID paymentId, BillerPaymentGateway.ProviderResult providerResult) {
    PaymentEntity payment =
        payments
            .findByIdForUpdate(paymentId)
            .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("Payment not found"));
    if (PaymentStatus.fromDatabaseValue(payment.getStatus()) != PaymentStatus.SENT_TO_BILLER) {
      return toResponse(payment);
    }

    payment.setBillerReference(providerResult.providerReference());
    switch (providerResult.outcome()) {
      case APPROVED -> {
        walletService.captureHold(paymentId, "SYSTEM|PAYMENTS");
        if (payment.getAgentId() != null) {
          commissions.creditCommission(
              paymentId, payment.getAgentId(), Money.of(payment.getFeeAmount()));
        }
        transition(
            payment, PaymentStatus.COMPLETED, null, "Biller confirmed payment", "SYSTEM|PAYMENTS");
        publishCompletedEvent(payment);
      }
      case ACCEPTED -> payment.setReasonCode(null);
      case DECLINED -> {
        String failureReason =
            providerResult.reasonCode() == null ? "BILLER_DECLINED" : providerResult.reasonCode();
        walletService.releaseHold(paymentId, "SYSTEM|PAYMENTS");
        transition(
            payment,
            PaymentStatus.FAILED,
            failureReason,
            "Biller declined payment",
            "SYSTEM|PAYMENTS");
        transition(
            payment,
            PaymentStatus.REFUNDED,
            "HOLD_RELEASED",
            "Released held funds after biller refusal",
            "SYSTEM|PAYMENTS");
        publishFailedEvent(payment, failureReason);
      }
      case UNKNOWN ->
          transition(
              payment,
              PaymentStatus.UNKNOWN,
              providerResult.reasonCode() == null
                  ? "BILLER_OUTCOME_UNKNOWN"
                  : providerResult.reasonCode(),
              "Biller outcome is unknown; funds remain held pending confirmation",
              "SYSTEM|PAYMENTS");
      default -> throw new IllegalStateException("Unsupported provider outcome");
    }
    payment.touch();
    payments.save(payment);
    return toResponse(payment);
  }

  /**
   * Executes the processCallback operation.
   */
  @Transactional
  public PaymentResponse processCallback(CallbackRequest callback) {
    PaymentEntity payment =
        payments.findByReferenceForUpdate(callback.paymentReference()).orElse(null);
    if (payment == null) {
      log.warn(
          "Biller callback received for unknown payment reference {}",
          callback.paymentReference());
      throw new DomainExceptions.NotFoundRequestException("Payment reference not found");
    }
    BillerCatalogPort.BillerServiceDetails callbackService =
        billerCatalog.getService(payment.getBillerServiceId());
    if (!callbackService.billerId().equals(callback.billerId())) {
      throw new DomainExceptions.BadRequestException(
          "Callback biller does not match the payment service");
    }

    String result = normalizeCallbackResult(callback.result());
    String payloadHash =
        sha256(
            callback.paymentReference() + "|" + result + "|" + callback.providerReference());
    BillerCallbackPort.CallbackRegistration registration =
        billerCallbacks.register(
            callback.billerId(), payment.getId(), callback.callbackReference(), payloadHash);
    if (registration.status() != BillerCallbackPort.RegistrationStatus.REGISTERED) {
      String eventStatus = registration.status().name();
      audit.record(
          "SYSTEM|BILLER_CALLBACK",
          "BILLER_CALLBACK_" + eventStatus,
          "PAYMENT",
          payment.getId(),
          null,
          eventStatus,
          "Repeated callback reference received",
          null);
      return toResponse(payment);
    }

    PaymentStatus current = PaymentStatus.fromDatabaseValue(payment.getStatus());
    if (current == PaymentStatus.COMPLETED
        || current == PaymentStatus.FAILED
        || current == PaymentStatus.REFUNDED
        || current == PaymentStatus.REJECTED) {
      billerCallbacks.markStatus(callback.billerId(), callback.callbackReference(), "CONFLICT");
      audit.record(
          "SYSTEM|BILLER_CALLBACK",
          "LATE_BILLER_CALLBACK_IGNORED",
          "PAYMENT",
          payment.getId(),
          null,
          "LATE_CALLBACK",
          "Callback arrived after the payment reached a final state",
          null);
      return toResponse(payment);
    }

    if (current != PaymentStatus.UNKNOWN && current != PaymentStatus.SENT_TO_BILLER) {
      billerCallbacks.markStatus(callback.billerId(), callback.callbackReference(), "CONFLICT");
      audit.record(
          "SYSTEM|BILLER_CALLBACK",
          "BILLER_CALLBACK_IGNORED",
          "PAYMENT",
          payment.getId(),
          null,
          "INVALID_CALLBACK_STATE",
          "Callback arrived before the payment was sent to the biller",
          null);
      return toResponse(payment);
    }

    if (result.equals("APPROVED")) {
      walletService.captureHold(payment.getId(), "SYSTEM|BILLER_CALLBACK");
      if (payment.getAgentId() != null) {
        commissions.creditCommission(
            payment.getId(), payment.getAgentId(), Money.of(payment.getFeeAmount()));
      }
      transition(
          payment,
          PaymentStatus.COMPLETED,
          null,
          "Biller callback confirmed payment",
          "SYSTEM|BILLER_CALLBACK");
    } else {
      walletService.releaseHold(payment.getId(), "SYSTEM|BILLER_CALLBACK");
      transition(
          payment,
          PaymentStatus.FAILED,
          "BILLER_DECLINED",
          "Biller callback declined payment",
          "SYSTEM|BILLER_CALLBACK");
      transition(
          payment,
          PaymentStatus.REFUNDED,
          "HOLD_RELEASED",
          "Released held funds after biller refusal callback",
          "SYSTEM|BILLER_CALLBACK");
    }

    payment.setBillerReference(callback.providerReference());
    payments.save(payment);
    billerCallbacks.markStatus(callback.billerId(), callback.callbackReference(), "PROCESSED");
    audit.record(
        "SYSTEM|BILLER_CALLBACK",
        "PAYMENT_CALLBACK_PROCESSED",
        "PAYMENT",
        payment.getId(),
        payment.getTotalAmount(),
        "BILLER_CALLBACK",
        null,
        null);
    if (result.equals("APPROVED")) {
      publishCompletedEvent(payment);
    } else {
      publishFailedEvent(payment, "BILLER_DECLINED");
    }
    return toResponse(payment);
  }

  /**
   * Resolves an {@code Unknown} payment during nightly reconciliation without duplicating logic or
   * violating the payment state machine.
   */
  @Transactional
  public void resolveUnknownFromReconciliation(
      UUID paymentId, boolean paid, String reasonCode, String actor) {
    PaymentEntity payment =
        payments
            .findByIdForUpdate(paymentId)
            .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("Payment not found"));
    if (PaymentStatus.fromDatabaseValue(payment.getStatus()) != PaymentStatus.UNKNOWN) {
      return;
    }

    String effectiveActor = (actor == null || actor.isBlank()) ? "SYSTEM|RECONCILIATION" : actor;
    if (paid) {
      walletService.captureHold(paymentId, effectiveActor);
      if (payment.getAgentId() != null) {
        commissions.creditCommission(
            paymentId, payment.getAgentId(), Money.of(payment.getFeeAmount()));
      }
      transition(
          payment,
          PaymentStatus.COMPLETED,
          null,
          "Confirmed by biller settlement file",
          effectiveActor);
      publishCompletedEvent(payment);
    } else {
      String failureReason =
          (reasonCode == null || reasonCode.isBlank()) ? "MISSING_IN_SETTLEMENT" : reasonCode;
      walletService.releaseHold(paymentId, effectiveActor);
      transition(
          payment,
          PaymentStatus.FAILED,
          failureReason,
          "Marked failed by reconciliation",
          effectiveActor);
      transition(
          payment,
          PaymentStatus.REFUNDED,
          "HOLD_RELEASED",
          "Released held funds after reconciliation failure",
          effectiveActor);
      publishFailedEvent(payment, failureReason);
    }
  }

  private void publishCompletedEvent(PaymentEntity payment) {
    eventPublisher.publish(
        PaymentOutcomeEvent.completed(
            payment.getId(),
            payment.getCustomerId(),
            payment.getAgentId(),
            payment.getReference(),
            payment.getBillAmount(),
            payment.getFeeAmount(),
            payment.getTotalAmount(),
            resolveBillerName(payment.getBillerServiceId()),
            Instant.now()));
  }

  private void publishFailedEvent(PaymentEntity payment, String failureReason) {
    eventPublisher.publish(
        PaymentOutcomeEvent.failed(
            payment.getId(),
            payment.getCustomerId(),
            payment.getAgentId(),
            payment.getReference(),
            payment.getBillAmount(),
            payment.getFeeAmount(),
            payment.getTotalAmount(),
            resolveBillerName(payment.getBillerServiceId()),
            failureReason,
            Instant.now()));
  }

  private String resolveBillerName(UUID billerServiceId) {
    try {
      return billerCatalog.findBillerNameByServiceId(billerServiceId).orElse(null);
    } catch (RuntimeException exception) {
      log.warn("Unable to resolve biller name for serviceId={}", billerServiceId, exception);
      return null;
    }
  }

  private BillerCatalogPort.BillerServiceDetails getService(UUID id) {
    BillerCatalogPort.BillerServiceDetails service = billerCatalog.getService(id);
    if (!service.active()) {
      throw new PaymentExceptions.UnprocessableEntity("SERVICE_DISABLED");
    }
    return service;
  }

  private BigDecimal dailyLimit(String accountType, String verificationLevel) {
    if (accountType.equals("AGENT")
        || (verificationLevel != null && verificationLevel.equalsIgnoreCase("VERIFIED"))) {
      return new BigDecimal("30000.00");
    }
    return new BigDecimal("5000.00");
  }

  private BigDecimal allowedMinimum(BillerCatalogPort.BillerServiceDetails service) {
    return service.minAmount().max(GLOBAL_MINIMUM);
  }

  private BigDecimal allowedMaximum(BillerCatalogPort.BillerServiceDetails service) {
    return service.maxAmount().min(GLOBAL_MAXIMUM);
  }

  private void validateInputs(
      BillerCatalogPort.BillerServiceDetails service, Map<String, String> values) {
    for (var field : service.requiredInputs().entrySet()) {
      String value = values.get(field.getKey());
      if (value == null || value.isBlank()) {
        throw new DomainExceptions.BadRequestException(
            "INVALID_INPUT: missing required field " + field.getKey());
      }
      if (field.getValue() != null
          && !field.getValue().isBlank()
          && !value.matches(field.getValue())) {
        throw new DomainExceptions.BadRequestException(
            "INVALID_INPUT: invalid format for field " + field.getKey());
      }
    }
  }

  private void transition(
      PaymentEntity payment,
      PaymentStatus next,
      String reasonCode,
      String reason,
      String actor) {
    final PaymentStatus current = PaymentStatus.fromDatabaseValue(payment.getStatus());
    stateMachine.transition(payment.getStatus(), next);
    payment.setStatus(next.databaseValue());
    payment.setReasonCode(reasonCode);
    payment.touch();
    payments.save(payment);
    history.save(
        new PaymentHistoryEntity(
            UUID.randomUUID(),
            payment.getId(),
            current.databaseValue(),
            next.databaseValue(),
            reason,
            actor,
            Instant.now()));
    audit.record(
        actor,
        "PAYMENT_STATE_CHANGED",
        "PAYMENT",
        payment.getId(),
        payment.getTotalAmount(),
        "PAYMENT_STATE_TRANSITION",
        reason,
        null);
  }

  private void addHistory(
      PaymentEntity payment,
      PaymentStatus from,
      PaymentStatus to,
      String reason,
      String actor) {
    history.save(
        new PaymentHistoryEntity(
            UUID.randomUUID(),
            payment.getId(),
            from == null ? null : from.databaseValue(),
            to.databaseValue(),
            reason,
            actor,
            Instant.now()));
  }

  private String normalizeCallbackResult(String value) {
    String result = value.trim().toUpperCase();
    if (result.equals("SUCCESS") || result.equals("APPROVED")) {
      return "APPROVED";
    }
    if (result.equals("FAILED") || result.equals("DECLINED")) {
      return "DECLINED";
    }
    throw new DomainExceptions.BadRequestException(
        "Callback result must be SUCCESS/APPROVED or FAILED/DECLINED");
  }

  private void lockIdempotencyKey(String ownerType, UUID ownerId, String key) {
    String resource = "PAYMENT_IDEMPOTENCY|" + ownerType + "|" + ownerId + "|" + key;
    Integer result =
        jdbc.queryForObject(
            // SQL Server opens the JDBC transaction only on table access.
            // The app lock needs the transaction to be open.
            "SET NOCOUNT ON; DECLARE @open int; "
                + "SELECT TOP (1) @open = 1 FROM dbo.IDEMPOTENCY_RECORDS WITH (NOLOCK); "
                + "DECLARE @result int; "
                + "EXEC @result = sp_getapplock @Resource = ?, @LockMode = 'Exclusive', "
                + "@LockOwner = 'Transaction', @LockTimeout = 15000; "
                + "SELECT @result;",
            Integer.class,
            resource);
    if (result == null || result < 0) {
      throw new DomainExceptions.ConflictRequestException(
          "Could not acquire the idempotency lock; retry with the same key");
    }
  }

  private String generateReference() {
    String date = LocalDate.now(CAIRO).format(DateTimeFormatter.BASIC_ISO_DATE);
    String reference;
    do {
      int suffix = ThreadLocalRandom.current().nextInt(100000, 1000000);
      reference = "PL-" + date + "-" + suffix;
    } while (payments.findByReference(reference).isPresent());
    return reference;
  }

  private PaymentResponse toResponse(PaymentEntity payment) {
    return new PaymentResponse(
        payment.getId(),
        payment.getReference(),
        payment.getStatus(),
        payment.getBillerServiceId(),
        payment.getBillAmount(),
        payment.getFeeAmount(),
        payment.getTotalAmount(),
        payment.getReasonCode(),
        payment.getCreatedAt());
  }

  private String hash(CreatePaymentRequest request) {
    try {
      String canonical =
          "PAYMENT|POST:/api/v1/payments|"
              + request.billerServiceId()
              + "|"
              + request.walletId()
              + "|"
              + request.billAmount().stripTrailingZeros().toPlainString()
              + "|"
              + json.writeValueAsString(new TreeMap<>(request.inputValues()));
      return sha256(canonical);
    } catch (Exception exception) {
      throw new DomainExceptions.BadRequestException(
          "Unable to calculate request fingerprint", exception);
    }
  }

  private String sha256(String value) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  /**
   * Defines PreparedPayment for the PayLink module.
   */
  public record PreparedPayment(
      UUID paymentId,
      UUID billerServiceId,
      String paymentReference,
      BigDecimal billAmount,
      Map<String, String> inputValues,
      PaymentResponse response,
      boolean providerCallRequired) {
    static PreparedPayment replay(PaymentResponse response) {
      return new PreparedPayment(null, null, null, null, null, response, false);
    }

    static PreparedPayment rejected(PaymentResponse response) {
      return new PreparedPayment(null, null, null, null, null, response, false);
    }

    static PreparedPayment ready(
        UUID paymentId,
        UUID serviceId,
        String reference,
        BigDecimal amount,
        Map<String, String> values,
        PaymentResponse response) {
      return new PreparedPayment(paymentId, serviceId, reference, amount, values, response, true);
    }
  }
}
