package com.paylink.accounts.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.paylink.accounts.domain.model.Wallet;
import com.paylink.accounts.domain.model.WalletType;
import com.paylink.accounts.domain.repository.WalletRepository;
import com.paylink.accounts.infrastructure.persistence.entity.CustomerEntity;
import com.paylink.accounts.infrastructure.persistence.repository.AgentJpaRepository;
import com.paylink.accounts.infrastructure.persistence.repository.CustomerJpaRepository;
import com.paylink.shared.exception.DomainExceptions;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentWalletPortAdapterTest {

  @Mock private WalletRepository walletRepository;
  @Mock private CustomerJpaRepository customerRepository;
  @Mock private AgentJpaRepository agentRepository;

  private PaymentWalletPortAdapter adapter;

  @BeforeEach
  void setUp() {
    adapter =
        new PaymentWalletPortAdapter(walletRepository, customerRepository, agentRepository);
  }

  @Test
  void returnsCustomerVerificationLevelWhenWalletIsOwnedAndCustomerIsActive() {
    UUID walletId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();
    when(walletRepository.findById(walletId))
        .thenReturn(Optional.of(new Wallet(walletId, WalletType.CUSTOMER)));
    when(walletRepository.isOwnedBy(walletId, customerId, WalletType.CUSTOMER)).thenReturn(true);
    when(customerRepository.findById(customerId))
        .thenReturn(
            Optional.of(
                new CustomerEntity(
                    customerId, "Ali", "01000000001", "hash", "VERIFIED", "ACTIVE")));

    String level = adapter.verifyOwnerAndGetVerificationLevel(walletId, customerId, "CUSTOMER");

    assertThat(level).isEqualTo("VERIFIED");
  }

  @Test
  void returnsVerifiedForOwnedActiveAgentWallet() {
    UUID walletId = UUID.randomUUID();
    UUID agentId = UUID.randomUUID();
    when(walletRepository.findById(walletId))
        .thenReturn(Optional.of(new Wallet(walletId, WalletType.AGENT)));
    when(walletRepository.isOwnedBy(walletId, agentId, WalletType.AGENT)).thenReturn(true);
    when(agentRepository.existsById(agentId)).thenReturn(true);

    String level = adapter.verifyOwnerAndGetVerificationLevel(walletId, agentId, "agent");

    assertThat(level).isEqualTo("VERIFIED");
  }

  @Test
  void rejectsMissingWallet() {
    UUID walletId = UUID.randomUUID();
    UUID ownerId = UUID.randomUUID();
    when(walletRepository.findById(walletId)).thenReturn(Optional.empty());

    assertThatThrownBy(
            () -> adapter.verifyOwnerAndGetVerificationLevel(walletId, ownerId, "CUSTOMER"))
        .isInstanceOf(DomainExceptions.NotFoundRequestException.class)
        .hasMessage("Wallet not found");
  }

  @Test
  void rejectsUnownedWallet() {
    UUID walletId = UUID.randomUUID();
    UUID ownerId = UUID.randomUUID();
    when(walletRepository.findById(walletId))
        .thenReturn(Optional.of(new Wallet(walletId, WalletType.CUSTOMER)));
    when(walletRepository.isOwnedBy(walletId, ownerId, WalletType.CUSTOMER)).thenReturn(false);

    assertThatThrownBy(
            () -> adapter.verifyOwnerAndGetVerificationLevel(walletId, ownerId, "CUSTOMER"))
        .isInstanceOf(DomainExceptions.ForbiddenRequestException.class)
        .hasMessage("You are not allowed to access this wallet");
  }

  @Test
  void rejectsBlockedCustomer() {
    UUID walletId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();
    when(walletRepository.findById(walletId))
        .thenReturn(Optional.of(new Wallet(walletId, WalletType.CUSTOMER)));
    when(walletRepository.isOwnedBy(walletId, customerId, WalletType.CUSTOMER)).thenReturn(true);
    when(customerRepository.findById(customerId))
        .thenReturn(
            Optional.of(
                new CustomerEntity(
                    customerId, "Ali", "01000000001", "hash", "BASIC", "BLOCKED")));

    assertThatThrownBy(
            () -> adapter.verifyOwnerAndGetVerificationLevel(walletId, customerId, "CUSTOMER"))
        .isInstanceOf(DomainExceptions.ForbiddenRequestException.class)
        .hasMessage("Customer account is not active");
  }
}
