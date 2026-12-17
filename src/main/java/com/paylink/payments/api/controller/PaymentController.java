package com.paylink.payments.api.controller;

import com.paylink.payments.api.dto.PaymentDtos.BillInquiryRequest;
import com.paylink.payments.api.dto.PaymentDtos.BillInquiryResponse;
import com.paylink.payments.api.dto.PaymentDtos.CallbackRequest;
import com.paylink.payments.api.dto.PaymentDtos.CreatePaymentRequest;
import com.paylink.payments.api.dto.PaymentDtos.PaymentDetailsResponse;
import com.paylink.payments.api.dto.PaymentDtos.PaymentHistoryResponse;
import com.paylink.payments.api.dto.PaymentDtos.PaymentResponse;
import com.paylink.payments.application.PaymentExceptions;
import com.paylink.payments.application.PaymentService;
import com.paylink.shared.api.ApiSuccessResponse;
import com.paylink.shared.security.annotation.Authenticated;
import com.paylink.shared.security.annotation.AuthorizedRole;
import com.paylink.shared.security.enums.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST endpoints for payment inquiry, payment processing, and payment history. */
@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {
  private static final Logger log = LoggerFactory.getLogger(PaymentController.class);
  private final PaymentService payments;
  private final String callbackSecret;

  public PaymentController(
      PaymentService payments,
      @Value("${app.billers.topupnet.callback-secret:${TOPUPNET_CALLBACK_SECRET:}}")
          String callbackSecret) {
    this.payments = payments;
    this.callbackSecret = callbackSecret;
  }

  /**
   * Executes the inquire operation.
   */
  @GetMapping("/inquiry/{serviceId}")
  @Authenticated
  @AuthorizedRole({Role.CUSTOMER, Role.AGENT})
  public ResponseEntity<ApiSuccessResponse<BillInquiryResponse>> inquire(
      @PathVariable UUID serviceId) {
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Bill inquiry details retrieved", 200,
            payments.inquire(serviceId), null));
  }

  /**
   * Executes the inquireProvider operation.
   */
  @PostMapping("/inquiry")
  @Authenticated
  @AuthorizedRole({Role.CUSTOMER, Role.AGENT})
  public ResponseEntity<ApiSuccessResponse<BillInquiryResponse>> inquireProvider(
      @Valid @RequestBody BillInquiryRequest body) {
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Provider bill inquiry completed", 200,
            payments.inquire(body), null));
  }

  /**
   * Executes the create operation.
   */
  @PostMapping
  @Authenticated
  @AuthorizedRole({Role.CUSTOMER, Role.AGENT})
  public ResponseEntity<ApiSuccessResponse<PaymentResponse>> create(
      @Valid @RequestBody CreatePaymentRequest body,
      @RequestHeader("Idempotency-Key") String key,
      HttpServletRequest request) {
    UUID actor = UUID.fromString((String) request.getAttribute("userId"));
    String role = (String) request.getAttribute("role");
    PaymentResponse result = payments.createPayment(body, actor, role, key);
    HttpStatus status = responseStatus(result.status());
    return ResponseEntity.status(status)
        .body(new ApiSuccessResponse<>("Payment request processed", status.value(), result, null));
  }

  /**
   * Executes the myPayments operation.
   */
  @GetMapping("/history")
  @Authenticated
  @AuthorizedRole({Role.CUSTOMER, Role.AGENT})
  public ResponseEntity<ApiSuccessResponse<List<PaymentResponse>>> myPayments(
      HttpServletRequest request) {
    UUID actor = UUID.fromString((String) request.getAttribute("userId"));
    String role = (String) request.getAttribute("role");
    List<PaymentResponse> result = payments.getMyPayments(actor, role);
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Payment history retrieved", 200, result, null));
  }

  @GetMapping("/reference/{reference}")
  @Authenticated
  @AuthorizedRole({Role.SUPPORT, Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<PaymentDetailsResponse>> byReference(
      @PathVariable String reference) {
    PaymentDetailsResponse result = payments.getPaymentByReference(reference);
    return ResponseEntity.ok(new ApiSuccessResponse<>("Payment retrieved", 200, result, null));
  }

  /**
   * Executes the get operation.
   */
  @GetMapping("/{paymentId}")
  @Authenticated
  @AuthorizedRole({Role.CUSTOMER, Role.AGENT})
  public ResponseEntity<ApiSuccessResponse<PaymentResponse>> get(
      @PathVariable UUID paymentId, HttpServletRequest request) {
    UUID actor = UUID.fromString((String) request.getAttribute("userId"));
    String role = (String) request.getAttribute("role");
    PaymentResponse result = payments.getPayment(paymentId, actor, role);
    return ResponseEntity.ok(new ApiSuccessResponse<>("Payment retrieved", 200, result, null));
  }

  /**
   * Executes the history operation.
   */
  @GetMapping("/{paymentId}/history")
  @Authenticated
  @AuthorizedRole({Role.CUSTOMER, Role.AGENT, Role.SUPPORT, Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<List<PaymentHistoryResponse>>> history(
      @PathVariable UUID paymentId, HttpServletRequest request) {
    UUID actor = UUID.fromString((String) request.getAttribute("userId"));
    String role = (String) request.getAttribute("role");
    List<PaymentHistoryResponse> result = payments.getHistory(paymentId, actor, role);
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Payment history retrieved", 200, result, null));
  }

  /** Provider callback protected by the shared secret agreed with Person 2. */
  @PostMapping("/callbacks/biller")
  public ResponseEntity<ApiSuccessResponse<PaymentResponse>> callback(
      @Valid @RequestBody CallbackRequest body,
      @RequestHeader(value = "X-Biller-Secret", required = false) String suppliedSecret) {
    if (callbackSecret.isBlank()
        || suppliedSecret == null
        || !MessageDigest.isEqual(
            callbackSecret.getBytes(StandardCharsets.UTF_8),
            suppliedSecret.getBytes(StandardCharsets.UTF_8))) {
      log.warn("Rejected biller callback because the shared secret was missing or invalid");
      throw new PaymentExceptions.UnauthorizedCallback("INVALID_CALLBACK_SECRET");
    }
    PaymentResponse result = payments.processCallback(body);
    return ResponseEntity.ok(new ApiSuccessResponse<>("Callback processed", 200, result, null));
  }

  private HttpStatus responseStatus(String paymentStatus) {
    return switch (paymentStatus) {
      case "Completed", "Refunded" -> HttpStatus.OK;
      case "SentToBiller", "Unknown" -> HttpStatus.ACCEPTED;
      case "Rejected" -> HttpStatus.UNPROCESSABLE_ENTITY;
      default -> HttpStatus.OK;
    };
  }

}
