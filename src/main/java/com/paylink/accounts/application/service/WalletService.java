package com.paylink.accounts.application.service;

import com.paylink.accounts.domain.model.LedgerBucket;
import com.paylink.accounts.domain.model.Wallet;
import com.paylink.accounts.domain.model.WalletBalance;
import com.paylink.accounts.domain.repository.WalletRepository;
import com.paylink.shared.exception.DomainExceptions;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WalletService {

    private final WalletRepository walletRepository;

    public WalletService(WalletRepository walletRepository) {
        this.walletRepository = walletRepository;
    }

    @Transactional(readOnly = true)
    public WalletBalance getWalletBalance(UUID walletId) {

        Wallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() ->
                        new DomainExceptions.NotFoundRequestException(
                                "Wallet not found"
                        )
                );

        BigDecimal availableBalance =
                walletRepository.sumAmountByWalletIdAndBucket(
                        wallet.id(),
                        LedgerBucket.AVAILABLE
                );

        BigDecimal heldBalance =
                walletRepository.sumAmountByWalletIdAndBucket(
                        wallet.id(),
                        LedgerBucket.HELD
                );

        BigDecimal totalBalance =
                availableBalance.add(heldBalance);

        return new WalletBalance(
                wallet.id(),
                availableBalance,
                heldBalance,
                totalBalance
        );
    }
}