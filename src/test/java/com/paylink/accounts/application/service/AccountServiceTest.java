package com.paylink.accounts.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.accounts.api.dto.AccountDtos.AuthResponse;
import com.paylink.accounts.api.dto.AccountDtos.LoginRequest;
import com.paylink.accounts.api.dto.AccountDtos.RegisterCustomerRequest;
import com.paylink.accounts.api.dto.AccountDtos.RegisterCustomerResponse;
import com.paylink.accounts.infrastructure.persistence.entity.CustomerEntity;
import com.paylink.accounts.infrastructure.persistence.entity.WalletEntity;
import com.paylink.accounts.infrastructure.persistence.repository.AgentJpaRepository;
import com.paylink.accounts.infrastructure.persistence.repository.CustomerJpaRepository;
import com.paylink.accounts.infrastructure.persistence.repository.WalletJpaRepository;
import com.paylink.shared.audit.service.AuditLogService;
import com.paylink.shared.exception.DomainExceptions;
import com.paylink.shared.security.enums.Role;
import com.paylink.shared.security.service.PasswordService;
import com.paylink.shared.security.service.TokenService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for AccountService registration and login. */
@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

  @Mock private CustomerJpaRepository customerRepository;
  @Mock private AgentJpaRepository agentRepository;
  @Mock private WalletJpaRepository walletRepository;
  @Mock private PasswordService passwordService;
  @Mock private TokenService tokenService;
  @Mock private AuditLogService auditLogService;

  @InjectMocks private AccountService accountService;

  @Test
  void registerCustomerSucceedsAndCreatesWallet() {
    when(customerRepository.existsByPhoneNumber("01012345678")).thenReturn(false);
    when(passwordService.hash(anyString())).thenReturn("hashed");
    when(customerRepository.saveAndFlush(any(CustomerEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));
    when(walletRepository.saveAndFlush(any(WalletEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));

    RegisterCustomerResponse response =
        accountService.registerCustomer(
            new RegisterCustomerRequest("Ahmed Mohamed", "01012345678", "secret123"));

    assertNotNull(response.customerId());
    assertNotNull(response.walletId());
    assertEquals("BASIC", response.verificationLevel());
    assertEquals("01012345678", response.phoneNumber());
    verify(customerRepository).saveAndFlush(any(CustomerEntity.class));
    verify(walletRepository).saveAndFlush(any(WalletEntity.class));
  }

  @Test
  void registerCustomerRejectsDuplicatePhone() {
    when(customerRepository.existsByPhoneNumber("01012345678")).thenReturn(true);

    assertThrows(
        DomainExceptions.ConflictRequestException.class,
        () ->
            accountService.registerCustomer(
                new RegisterCustomerRequest("Ahmed Mohamed", "01012345678", "secret123")));

    verify(customerRepository, never()).saveAndFlush(any());
  }

  @Test
  void loginCustomerReturnsTokens() {
    UUID customerId = UUID.randomUUID();
    UUID walletId = UUID.randomUUID();

    CustomerEntity customer =
        new CustomerEntity(
            customerId, "Ahmed Mohamed", "01012345678", "hashed", "BASIC", "ACTIVE");

    when(customerRepository.findByPhoneNumber("01012345678")).thenReturn(Optional.of(customer));
    when(passwordService.compare("secret123", "hashed")).thenReturn(true);
    when(walletRepository.findByCustomerId(customerId))
        .thenReturn(
            Optional.of(
                new WalletEntity(
                    walletId,
                    com.paylink.accounts.domain.model.WalletType.CUSTOMER,
                    customerId,
                    null,
                    null)));
    when(tokenService.generateAccessToken(customerId.toString(), "CUSTOMER")).thenReturn("access");
    when(tokenService.generateRefreshToken(customerId.toString(), "CUSTOMER"))
        .thenReturn("refresh");

    // LoginRequest fields order: role, identifier, password
    AuthResponse response =
        accountService.login(new LoginRequest("CUSTOMER", "01012345678", "secret123"));

    assertEquals(customerId, response.accountId());
    assertEquals(walletId, response.walletId());
    assertEquals("CUSTOMER", response.role());
    assertEquals("access", response.accessToken());
    assertEquals("refresh", response.refreshToken());
  }

  @Test
  void loginRejectsWrongPassword() {
    UUID customerId = UUID.randomUUID();
    CustomerEntity customer =
        new CustomerEntity(
            customerId, "Ahmed Mohamed", "01012345678", "hashed", "BASIC", "ACTIVE");

    when(customerRepository.findByPhoneNumber("01012345678")).thenReturn(Optional.of(customer));
    when(passwordService.compare("wrong", "hashed")).thenReturn(false);

    assertThrows(
        DomainExceptions.UnauthorizedRequestException.class,
        () -> accountService.login(new LoginRequest("CUSTOMER", "01012345678", "wrong")));
  }

  @Test
  void loginSupportAndAdminUsesConfiguredProviderAndDoesNotRequireWallet() {
    UUID supportId = UUID.fromString("00000000-0000-0000-0000-000000000101");
    PrivilegedAccountAuthProvider provider =
        new PrivilegedAccountAuthProvider(
            passwordService,
            supportId.toString(),
            "support@paylink.local",
            "",
            "SupportPass#1",
            "",
            "",
            "",
            "");

    AccountService service =
        new AccountService(
            customerRepository,
            agentRepository,
            walletRepository,
            passwordService,
            tokenService,
            auditLogService,
            provider);

    when(tokenService.generateAccessToken(supportId.toString(), Role.SUPPORT.name()))
        .thenReturn("support-access");
    when(tokenService.generateRefreshToken(supportId.toString(), Role.SUPPORT.name()))
        .thenReturn("support-refresh");

    AuthResponse response =
        service.login(new LoginRequest("SUPPORT", "support@paylink.local", "SupportPass#1"));

    assertEquals(supportId, response.accountId());
    assertNull(response.walletId());
    assertEquals("SUPPORT", response.role());
    assertEquals("support-access", response.accessToken());

    assertThrows(
        DomainExceptions.UnauthorizedRequestException.class,
        () -> service.login(new LoginRequest("ADMIN", "admin@paylink.local", "anything")));
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> service.login(new LoginRequest("SUPERUSER", "x", "y")));
  }
}

