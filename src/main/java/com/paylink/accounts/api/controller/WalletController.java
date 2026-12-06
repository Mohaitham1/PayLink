package com.paylink.accounts.api.controller;

import com.paylink.accounts.api.dto.WalletBalanceResponse;
import com.paylink.accounts.application.service.WalletService;
import com.paylink.accounts.domain.model.WalletBalance;
import com.paylink.shared.api.ApiSuccessResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST controller that exposes wallet endpoints. */
@RestController
@RequestMapping("/api/v1/accounts/wallets")
public class WalletController {

  private final WalletService walletService;

  public WalletController(WalletService walletService) {
    this.walletService = walletService;
  }

  /**
   * Returns the available, held and total balance of a wallet.
   *
   * @param walletId the identifier of the wallet
   * @return the wallet balance wrapped in a success response
   */
  @GetMapping("/{walletId}/balance")
  public ResponseEntity<ApiSuccessResponse<WalletBalanceResponse>> getWalletBalance(
      @PathVariable UUID walletId) {

    WalletBalance balance = walletService.getWalletBalance(walletId);

    WalletBalanceResponse response =
        new WalletBalanceResponse(
            balance.walletId(),
            balance.availableBalance(),
            balance.heldBalance(),
            balance.totalBalance());

    return ResponseEntity.ok(
        new ApiSuccessResponse<>(
            "Wallet balance retrieved successfully", HttpStatus.OK.value(), response, null));
  }
}
