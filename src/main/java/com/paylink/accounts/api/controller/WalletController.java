package com.paylink.accounts.api.controller;

import com.paylink.accounts.api.dto.AccountDtos.HoldRequest;
import com.paylink.accounts.api.dto.AccountDtos.HoldResponse;
import com.paylink.accounts.api.dto.AccountDtos.LedgerEntryResponse;
import com.paylink.accounts.api.dto.AccountDtos.TopUpRequest;
import com.paylink.accounts.api.dto.AccountDtos.TopUpResponse;
import com.paylink.accounts.api.dto.AccountDtos.WalletBalanceResponse;
import com.paylink.accounts.application.service.WalletService;
import com.paylink.accounts.domain.model.Hold;
import com.paylink.shared.api.ApiSuccessResponse;
import com.paylink.shared.security.annotation.Authenticated;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST controller for wallet operations. */
@RestController
@RequestMapping("/api/v1/accounts/wallets")
@SecurityRequirement(name = "bearerAuth")
public class WalletController {

  private final WalletService walletService;

  public WalletController(WalletService walletService) {
    this.walletService = walletService;
  }

  /**
   * Returns the balance for an owned wallet.
   *
   * @param walletId the wallet identifier
   * @param request the authenticated HTTP request
   * @return the wallet balance response
   */
  @Authenticated
  @Operation(
      summary = "Get wallet balance",
      description = "Retrieves the wallet balance for its owner.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Wallet balance retrieved successfully"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Not allowed to access this wallet"),
    @ApiResponse(responseCode = "404", description = "Wallet not found")
  })
  @GetMapping("/{walletId}/balance")
  public ResponseEntity<ApiSuccessResponse<WalletBalanceResponse>> getBalance(
      @PathVariable UUID walletId, HttpServletRequest request) {

    UUID ownerId = getUserId(request);
    String role = getRole(request);

    var balance = walletService.getWalletBalance(walletId, ownerId, role);

    WalletBalanceResponse response =
        new WalletBalanceResponse(
            balance.walletId(),
            balance.availableBalance(),
            balance.heldBalance(),
            balance.totalBalance());

    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Wallet balance retrieved successfully", 200, response, null));
  }

  /**
   * Tops up an owned wallet.
   *
   * @param walletId the wallet identifier
   * @param topUpRequest the top-up request payload
   * @param request the authenticated HTTP request
   * @return the top-up response
   */
  @Authenticated
  @Operation(
      summary = "Top up wallet",
      description = "Adds funds to the wallet within the owner's verification limits.")
  @ApiResponses({
    @ApiResponse(responseCode = "201", description = "Wallet topped up successfully"),
    @ApiResponse(responseCode = "400", description = "Invalid amount or top-up limit exceeded"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Not allowed to access this wallet"),
    @ApiResponse(responseCode = "404", description = "Wallet not found")
  })
  @PostMapping("/{walletId}/topup")
  public ResponseEntity<ApiSuccessResponse<TopUpResponse>> topUp(
      @PathVariable UUID walletId,
      @Valid @RequestBody TopUpRequest topUpRequest,
      HttpServletRequest request) {

    UUID ownerId = getUserId(request);
    String role = getRole(request);
    String actor = ownerId + "|" + role;

    TopUpResponse response =
        walletService.topUp(walletId, topUpRequest.amount(), actor, ownerId, role);

    return ResponseEntity.status(HttpStatus.CREATED)
        .body(new ApiSuccessResponse<>("Wallet topped up successfully", 201, response, null));
  }

  /**
   * Returns recent ledger entries for an owned wallet.
   *
   * @param walletId the wallet identifier
   * @param request the authenticated HTTP request
   * @return the recent ledger entries
   */
  @Authenticated
  @Operation(
      summary = "Get wallet ledger",
      description = "Retrieves the latest ledger entries for the wallet.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Ledger retrieved successfully"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Not allowed to access this wallet"),
    @ApiResponse(responseCode = "404", description = "Wallet not found")
  })
  @GetMapping("/{walletId}/ledger")
  public ResponseEntity<ApiSuccessResponse<List<LedgerEntryResponse>>> getLedger(
      @PathVariable UUID walletId, HttpServletRequest request) {

    UUID ownerId = getUserId(request);
    String role = getRole(request);

    List<LedgerEntryResponse> response =
        walletService.getLedger(walletId, ownerId, role);

    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Ledger retrieved successfully", 200, response, null));
  }

  /**
   * Places a hold on funds in an owned wallet.
   *
   * @param walletId the wallet identifier
   * @param holdRequest the hold request payload
   * @param request the authenticated HTTP request
   * @return the created hold response
   */
  @Authenticated
  @Operation(
      summary = "Place wallet hold",
      description = "Reserves wallet funds for a payment within the owner's verification limit.")
  @ApiResponses({
    @ApiResponse(responseCode = "201", description = "Funds held successfully"),
    @ApiResponse(
        responseCode = "400",
        description = "Invalid amount, hold limit exceeded, or insufficient balance"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Not allowed to access this wallet"),
    @ApiResponse(responseCode = "404", description = "Wallet not found")
  })
  @PostMapping("/{walletId}/holds")
  public ResponseEntity<ApiSuccessResponse<HoldResponse>> placeHold(
      @PathVariable UUID walletId,
      @Valid @RequestBody HoldRequest holdRequest,
      HttpServletRequest request) {

    UUID ownerId = getUserId(request);
    String role = getRole(request);
    String actor = ownerId + "|" + role;

    Hold hold =
        walletService.placeHoldForOwner(
            walletId,
            holdRequest.paymentId(),
            holdRequest.amount(),
            actor,
            ownerId,
            role);

    return ResponseEntity.status(HttpStatus.CREATED)
        .body(
            new ApiSuccessResponse<>(
                "Funds held successfully", 201, toHoldResponse(hold), null));
  }

  /**
   * Captures an active hold owned by the authenticated user.
   *
   * @param paymentId the payment identifier
   * @param request the authenticated HTTP request
   * @return the captured hold response
   */
  @Authenticated
  @Operation(summary = "Capture wallet hold", description = "Captures funds from an active hold.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Hold captured successfully"),
    @ApiResponse(responseCode = "400", description = "Hold is not active"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Not allowed to access this hold"),
    @ApiResponse(responseCode = "404", description = "Hold not found")
  })
  @PostMapping("/holds/{paymentId}/capture")
  public ResponseEntity<ApiSuccessResponse<HoldResponse>> captureHold(
      @PathVariable UUID paymentId, HttpServletRequest request) {

    UUID ownerId = getUserId(request);
    String role = getRole(request);
    String actor = ownerId + "|" + role;

    Hold hold =
        walletService.captureHoldForOwner(paymentId, actor, ownerId, role);

    return ResponseEntity.ok(
        new ApiSuccessResponse<>(
            "Hold captured successfully", 200, toHoldResponse(hold), null));
  }

  /**
   * Releases an active hold owned by the authenticated user.
   *
   * @param paymentId the payment identifier
   * @param request the authenticated HTTP request
   * @return the released hold response
   */
  @Authenticated
  @Operation(
      summary = "Release wallet hold",
      description = "Releases an active hold and returns its funds to the available balance.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Hold released successfully"),
    @ApiResponse(responseCode = "400", description = "Hold is not active"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Not allowed to access this hold"),
    @ApiResponse(responseCode = "404", description = "Hold not found")
  })
  @PostMapping("/holds/{paymentId}/release")
  public ResponseEntity<ApiSuccessResponse<HoldResponse>> releaseHold(
      @PathVariable UUID paymentId, HttpServletRequest request) {

    UUID ownerId = getUserId(request);
    String role = getRole(request);
    String actor = ownerId + "|" + role;

    Hold hold =
        walletService.releaseHoldForOwner(paymentId, actor, ownerId, role);

    return ResponseEntity.ok(
        new ApiSuccessResponse<>(
            "Hold released successfully", 200, toHoldResponse(hold), null));
  }

  /**
   * Refunds a captured hold owned by the authenticated user.
   *
   * @param paymentId the payment identifier
   * @param request the authenticated HTTP request
   * @return the refunded hold response
   */
  @Authenticated
  @Operation(summary = "Refund wallet hold", description = "Refunds a previously captured hold.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Hold refunded successfully"),
    @ApiResponse(
        responseCode = "400",
        description = "Only captured holds can be refunded or hold was already refunded"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Not allowed to access this hold"),
    @ApiResponse(responseCode = "404", description = "Hold or original capture entry not found")
  })
  @PostMapping("/holds/{paymentId}/refund")
  public ResponseEntity<ApiSuccessResponse<HoldResponse>> refundHold(
      @PathVariable UUID paymentId, HttpServletRequest request) {

    UUID ownerId = getUserId(request);
    String role = getRole(request);
    String actor = ownerId + "|" + role;

    Hold hold =
        walletService.refundHoldForOwner(paymentId, actor, ownerId, role);

    return ResponseEntity.ok(
        new ApiSuccessResponse<>(
            "Hold refunded successfully", 200, toHoldResponse(hold), null));
  }

  private HoldResponse toHoldResponse(Hold hold) {
    return new HoldResponse(
        hold.id(),
        hold.walletId(),
        hold.paymentId(),
        hold.amount(),
        hold.status(),
        hold.createdAt(),
        hold.updatedAt());
  }

  private UUID getUserId(HttpServletRequest request) {
    return UUID.fromString((String) request.getAttribute("userId"));
  }

  private String getRole(HttpServletRequest request) {
    return (String) request.getAttribute("role");
  }
}
