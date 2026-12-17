package com.paylink.payments.application;

import com.paylink.billercatalog.application.port.BillerCatalogPort;
import com.paylink.fees.application.service.FeeCalculator;
import com.paylink.payments.api.dto.PaymentDtos.BillInquiryRequest;
import com.paylink.payments.api.dto.PaymentDtos.BillInquiryResponse;
import com.paylink.payments.api.dto.PaymentDtos.CallbackRequest;
import com.paylink.payments.api.dto.PaymentDtos.CreatePaymentRequest;
import com.paylink.payments.api.dto.PaymentDtos.PaymentDetailsResponse;
import com.paylink.payments.api.dto.PaymentDtos.PaymentHistoryResponse;
import com.paylink.payments.api.dto.PaymentDtos.PaymentResponse;
import com.paylink.payments.infrastructure.persistence.repository.PaymentHistoryJpaRepository;
import com.paylink.payments.infrastructure.persistence.repository.PaymentJpaRepository;
import com.paylink.shared.exception.DomainExceptions;
import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Non-transactional payment orchestrator and read API. */
@Service
public class PaymentService {
  private static final BigDecimal GLOBAL_MINIMUM = new BigDecimal("5.00");
  private static final BigDecimal GLOBAL_MAXIMUM = new BigDecimal("10000.00");
  private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

  private final PaymentTransactionService transactions;
  private final PaymentJpaRepository payments;
  private final PaymentHistoryJpaRepository history;
  private final BillerCatalogPort billerCatalog;
  private final FeeCalculator fees;
  private final BillerPaymentGateway biller;

  /**
   * Executes the PaymentService operation.
   */
  public PaymentService(
      PaymentTransactionService transactions,
      PaymentJpaRepository payments,
      PaymentHistoryJpaRepository history,
      BillerCatalogPort billerCatalog,
      FeeCalculator fees,
      BillerPaymentGateway biller) {
    this.transactions = transactions;
    this.payments = payments;
    this.history = history;
    this.billerCatalog = billerCatalog;
    this.fees = fees;
    this.biller = biller;
  }

  /**
   * Executes the inquire operation.
   */
  @Transactional(readOnly = true)
  public BillInquiryResponse inquire(UUID serviceId) {
    BillerCatalogPort.BillerServiceDetails service = getService(serviceId);
    return new BillInquiryResponse(
        service.id(), service.name(), service.minAmount(), service.maxAmount(),
        requiredInputs(service), "INPUTS_REQUIRED", null, null, null, false, null, null);
  }

  /**
   * Executes the inquire operation.
   */
  public BillInquiryResponse inquire(BillInquiryRequest request) {
    if (!biller.isConfigured()) {
      throw new PaymentExceptions.ServiceUnavailable("BILLER_ADAPTER_NOT_CONFIGURED");
    }
    BillerCatalogPort.BillerServiceDetails service = getService(request.billerServiceId());
    validateInputs(service, request.inputValues());
    BillerPaymentGateway.ProviderInquiryResult result;
    try {
      result = biller.inquire(service.id(), request.inputValues());
    } catch (RuntimeException exception) {
      log.warn("Biller inquiry failed for service {}", service.id(), exception);
      throw new PaymentExceptions.ServiceUnavailable("BILLER_UNAVAILABLE");
    }
    if (result == null || result.outcome() == BillerPaymentGateway.Outcome.UNKNOWN) {
      throw new PaymentExceptions.ServiceUnavailable("BILLER_UNAVAILABLE");
    }
    if (result.outcome() == BillerPaymentGateway.Outcome.DECLINED) {
      return new BillInquiryResponse(
          service.id(), service.name(), service.minAmount(), service.maxAmount(),
          requiredInputs(service), "DECLINED", result.billAmount(), null, null, false,
          result.providerReference(), result.reasonCode());
    }
    if (result.outcome() != BillerPaymentGateway.Outcome.APPROVED
        || result.billAmount() == null
        || result.billAmount().scale() > 2) {
      throw new PaymentExceptions.ServiceUnavailable("BILLER_INVALID_INQUIRY_RESPONSE");
    }

    BigDecimal minimum = allowedMinimum(service);
    BigDecimal maximum = allowedMaximum(service);
    boolean payable =
        result.billAmount().compareTo(minimum) >= 0
            && result.billAmount().compareTo(maximum) <= 0;
    String reasonCode = null;
    if (result.billAmount().compareTo(minimum) < 0) {
      reasonCode = "AMOUNT_BELOW_MINIMUM";
    } else if (result.billAmount().compareTo(maximum) > 0) {
      reasonCode = "AMOUNT_ABOVE_MAXIMUM";
    }

    BigDecimal fee =
        result.billAmount().signum() > 0
            ? fees.calculateFee(service.id(), Money.of(result.billAmount())).amount()
            : BigDecimal.ZERO.setScale(2);
    BigDecimal total = result.billAmount().add(fee);
    return new BillInquiryResponse(
        service.id(), service.name(), service.minAmount(), service.maxAmount(),
        requiredInputs(service), "APPROVED", result.billAmount(), fee, total, payable,
        result.providerReference(), reasonCode);
  }

  /** The wallet-hold transaction commits before this method calls the external biller. */
  public PaymentResponse createPayment(
      CreatePaymentRequest request, UUID actorId, String role, String idempotencyKey) {
    PaymentTransactionService.PreparedPayment prepared =
        transactions.preparePayment(request, actorId, role, idempotencyKey, biller.isConfigured());
    if (!prepared.providerCallRequired()) {
      return prepared.response();
    }

    BillerPaymentGateway.ProviderResult providerResult;
    try {
      providerResult =
          biller.pay(
              prepared.billerServiceId(),
              prepared.paymentReference(),
              prepared.billAmount(),
              prepared.inputValues());
      if (providerResult == null || providerResult.outcome() == null) {
        providerResult =
            new BillerPaymentGateway.ProviderResult(
                BillerPaymentGateway.Outcome.UNKNOWN, null, "BILLER_OUTCOME_UNKNOWN");
      }
    } catch (RuntimeException exception) {
      log.warn(
          "Biller payment outcome is unknown for reference {}",
          prepared.paymentReference(),
          exception);
      providerResult =
          new BillerPaymentGateway.ProviderResult(
              BillerPaymentGateway.Outcome.UNKNOWN, null, "BILLER_OUTCOME_UNKNOWN");
    }
    return transactions.finalizeProviderResponse(prepared.paymentId(), providerResult);
  }

  /**
   * Executes the getMyPayments operation.
   */
  @Transactional(readOnly = true)
  public List<PaymentResponse> getMyPayments(UUID actorId, String role) {
    if (role.equals("CUSTOMER")) {
      return payments.findTop50ByCustomerIdOrderByCreatedAtDesc(actorId).stream()
          .map(this::toResponse)
          .toList();
    }
    if (role.equals("AGENT")) {
      return payments.findTop50ByAgentIdOrderByCreatedAtDesc(actorId).stream()
          .map(this::toResponse)
          .toList();
    }
    throw new DomainExceptions.ForbiddenRequestException(
        "Only customers and agents can view payment history");
  }

  @Transactional(readOnly = true)
  public PaymentResponse getPayment(UUID paymentId, UUID actorId, String role) {
    return toResponse(findOwnedPayment(paymentId, actorId, role));
  }

  /**
   * Executes the getPaymentByReference operation.
   */
  @Transactional(readOnly = true)
  public PaymentDetailsResponse getPaymentByReference(String reference) {
    PaymentEntityLookup lookup = findPaymentByReference(reference);
    List<PaymentHistoryResponse> paymentHistory =
        getHistory(lookup.paymentId(), null, "SUPPORT");
    return new PaymentDetailsResponse(lookup.response(), paymentHistory);
  }

  /**
   * Executes the getHistory operation.
   */
  @Transactional(readOnly = true)
  public List<PaymentHistoryResponse> getHistory(UUID paymentId, UUID actorId, String role) {
    if (role.equals("CUSTOMER") || role.equals("AGENT")) {
      findOwnedPayment(paymentId, actorId, role);
    } else if (!role.equals("SUPPORT") && !role.equals("ADMIN")) {
      throw new DomainExceptions.ForbiddenRequestException("You cannot view payment history");
    }
    if (!payments.existsById(paymentId)) {
      throw new DomainExceptions.NotFoundRequestException("Payment not found");
    }
    return history.findByPaymentIdOrderByOccurredAtAsc(paymentId).stream()
        .map(
            entry ->
                new PaymentHistoryResponse(
                    entry.getId(), entry.getFromStatus(), entry.getToStatus(), entry.getReason(),
                    entry.getActor(), entry.getOccurredAt()))
        .toList();
  }

  public PaymentResponse processCallback(CallbackRequest callback) {
    return transactions.processCallback(callback);
  }

  private BillerCatalogPort.BillerServiceDetails getService(UUID id) {
    BillerCatalogPort.BillerServiceDetails service = billerCatalog.getService(id);
    if (!service.active()) {
      throw new PaymentExceptions.UnprocessableEntity("SERVICE_DISABLED");
    }
    return service;
  }

  private BigDecimal allowedMinimum(BillerCatalogPort.BillerServiceDetails service) {
    return service.minAmount().max(GLOBAL_MINIMUM);
  }

  private BigDecimal allowedMaximum(BillerCatalogPort.BillerServiceDetails service) {
    return service.maxAmount().min(GLOBAL_MAXIMUM);
  }

  private Map<String, String> requiredInputs(BillerCatalogPort.BillerServiceDetails service) {
    return service.requiredInputs();
  }

  private void validateInputs(BillerCatalogPort.BillerServiceDetails service,
      Map<String, String> values) {
    for (var field : service.requiredInputs().entrySet()) {
      String value = values.get(field.getKey());
      if (value == null || value.isBlank()) {
        throw new DomainExceptions.BadRequestException(
            "INVALID_INPUT: missing required field " + field.getKey());
      }
      if (field.getValue() != null && !field.getValue().isBlank()
          && !value.matches(field.getValue())) {
        throw new DomainExceptions.BadRequestException(
            "INVALID_INPUT: invalid format for field " + field.getKey());
      }
    }
  }

  private PaymentEntityLookup findPaymentByReference(String reference) {
    var payment =
        payments
            .findByReference(reference)
            .orElseThrow(
                () -> new DomainExceptions.NotFoundRequestException("Payment reference not found"));
    return new PaymentEntityLookup(payment.getId(), toResponse(payment));
  }

  private com.paylink.payments.infrastructure.persistence.entity.PaymentEntity findOwnedPayment(
      UUID id, UUID actor, String role) {
    return (role.equals("CUSTOMER")
            ? payments.findByIdAndCustomerId(id, actor)
            : payments.findByIdAndAgentId(id, actor))
        .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("Payment not found"));
  }

  private PaymentResponse toResponse(
      com.paylink.payments.infrastructure.persistence.entity.PaymentEntity payment) {
    return new PaymentResponse(
        payment.getId(), payment.getReference(), payment.getStatus(), payment.getBillerServiceId(),
        payment.getBillAmount(), payment.getFeeAmount(), payment.getTotalAmount(),
        payment.getReasonCode(), payment.getCreatedAt());
  }

  private record PaymentEntityLookup(UUID paymentId, PaymentResponse response) {}
}
