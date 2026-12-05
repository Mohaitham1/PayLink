package com.paylink.accounts.api.controller;

import com.paylink.accounts.api.dto.WalletBalanceResponse;
import com.paylink.accounts.application.service.WalletService;
import com.paylink.accounts.domain.model.WalletBalance;
import com.paylink.shared.api.ApiSuccessResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/accounts/wallets")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping("/{walletId}/balance")
    public ResponseEntity<ApiSuccessResponse<WalletBalanceResponse>>
            getWalletBalance(@PathVariable UUID walletId) {

        WalletBalance balance =
                walletService.getWalletBalance(walletId);

        WalletBalanceResponse response =
                new WalletBalanceResponse(
                        balance.walletId(),
                        balance.availableBalance(),
                        balance.heldBalance(),
                        balance.totalBalance()
                );

        return ResponseEntity.ok(
                new ApiSuccessResponse<>(
                        "Wallet balance retrieved successfully",
                        HttpStatus.OK.value(),
                        response,
                        null
                )
        );
    }
}