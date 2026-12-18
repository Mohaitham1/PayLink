package com.paylink.accounts.infrastructure.adapter;

import com.paylink.accounts.application.port.PaymentWalletPort;
import com.paylink.accounts.domain.model.Wallet;
import com.paylink.accounts.domain.model.WalletType;
import com.paylink.accounts.domain.repository.WalletRepository;
import com.paylink.accounts.infrastructure.persistence.entity.CustomerEntity;
import com.paylink.accounts.infrastructure.persistence.repository.AgentJpaRepository;
import com.paylink.accounts.infrastructure.persistence.repository.CustomerJpaRepository;
import com.paylink.shared.exception.DomainExceptions;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Accounts adapter implementing {@link PaymentWalletPort} so Payments can validate wallet
 * ownership and customer/agent verification levels without touching Accounts persistence internals.
 */
@Component
public class PaymentWalletPortAdapter implements PaymentWalletPort {

  private final WalletRepository walletRepository;
  private final CustomerJpaRepository customerRepository;
  private final AgentJpaRepository agentRepository;

  /** Creates the payment wallet adapter. */
  public PaymentWalletPortAdapter(
      WalletRepository walletRepository,
      CustomerJpaRepository customerRepository,
      AgentJpaRepository agentRepository) {
    this.walletRepository =
        Objects.requireNonNull(walletRepository, "walletRepository must not be null");
    this.customerRepository =
        Objects.requireNonNull(customerRepository, "customerRepository must not be null");
    this.agentRepository =
        Objects.requireNonNull(agentRepository, "agentRepository must not be null");
  }

  @Override
  @Transactional(readOnly = true)
  public String verifyOwnerAndGetVerificationLevel(UUID walletId, UUID ownerId, String ownerType) {
    if (walletId == null || ownerId == null) {
      throw new DomainExceptions.BadRequestException("walletId and ownerId are required");
    }

    Wallet wallet =
        walletRepository
            .findById(walletId)
            .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("Wallet not found"));

    WalletType expectedType = resolveOwnerType(ownerType);
    if (expectedType == null
        || wallet.walletType() != expectedType
        || !walletRepository.isOwnedBy(walletId, ownerId, expectedType)) {
      throw new DomainExceptions.ForbiddenRequestException(
          "You are not allowed to access this wallet");
    }

    if (expectedType == WalletType.CUSTOMER) {
      CustomerEntity customer =
          customerRepository
              .findById(ownerId)
              .orElseThrow(
                  () -> new DomainExceptions.NotFoundRequestException("Customer not found"));

      if (!"ACTIVE".equalsIgnoreCase(customer.getStatus())) {
        throw new DomainExceptions.ForbiddenRequestException("Customer account is not active");
      }

      String level = customer.getVerificationLevel();
      if (level == null || level.isBlank()) {
        return "BASIC";
      }
      return level.trim().toUpperCase(Locale.ROOT);
    }

    if (!agentRepository.existsById(ownerId)) {
      throw new DomainExceptions.NotFoundRequestException("Agent not found");
    }
    return "VERIFIED";
  }

  private static WalletType resolveOwnerType(String ownerType) {
    if (ownerType == null) {
      return null;
    }
    return switch (ownerType.trim().toUpperCase(Locale.ROOT)) {
      case "CUSTOMER" -> WalletType.CUSTOMER;
      case "AGENT" -> WalletType.AGENT;
      default -> null;
    };
  }
}
