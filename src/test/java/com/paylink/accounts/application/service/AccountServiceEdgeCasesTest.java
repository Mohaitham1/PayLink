package com.paylink.accounts.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.accounts.api.dto.AccountDtos.AuthResponse;
import com.paylink.accounts.api.dto.AccountDtos.LoginRequest;
import com.paylink.accounts.api.dto.AccountDtos.RegisterAgentRequest;
import com.paylink.accounts.api.dto.AccountDtos.RegisterAgentResponse;
import com.paylink.accounts.domain.model.WalletType;
import com.paylink.accounts.infrastructure.persistence.entity.AgentEntity;
import com.paylink.accounts.infrastructure.persistence.entity.WalletEntity;
import com.paylink.shared.exception.DomainExceptions;
import com.paylink.shared.security.service.PasswordService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

/** Additional unit tests for agent account registration and login. */
@ExtendWith(MockitoExtension.class)
class AccountServiceEdgeCasesTest {

  @Mock private com.paylink.accounts.infrastructure.persistence.repository.CustomerJpaRepository
      customerRepository;
  @Mock private com.paylink.accounts.infrastructure.persistence.repository.AgentJpaRepository
      agentRepository;
  @Mock private com.paylink.accounts.infrastructure.persistence.repository.WalletJpaRepository
      walletRepository;
  @Mock private PasswordService passwordService;
  @Mock private com.paylink.shared.security.service.TokenService tokenService;
  @Mock private com.paylink.shared.audit.service.AuditLogService auditLogService;

  @InjectMocks private AccountService accountService;

  @Test
  void registerAgentCreatesAgentAndWallet() {
    when(agentRepository.existsByTerminalId("TERM-100")).thenReturn(false);
    when(passwordService.hash(anyString())).thenReturn("hashed");
    when(agentRepository.saveAndFlush(any(AgentEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(walletRepository.saveAndFlush(any(WalletEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    RegisterAgentResponse response =
        accountService.registerAgent(
            new RegisterAgentRequest("Agent One", "TERM-100", "secret123"));

    assertNotNull(response.agentId());
    assertNotNull(response.walletId());
    assertEquals("TERM-100", response.terminalId());
    verify(agentRepository).saveAndFlush(any(AgentEntity.class));
    verify(walletRepository).saveAndFlush(any(WalletEntity.class));
  }

  @Test
  void registerAgentRejectsDuplicateTerminalId() {
    when(agentRepository.existsByTerminalId("TERM-100")).thenReturn(true);

    assertThrows(
        DomainExceptions.ConflictRequestException.class,
        () ->
            accountService.registerAgent(
                new RegisterAgentRequest("Agent One", "TERM-100", "secret123")));

    verify(agentRepository, never()).saveAndFlush(any());
    verify(walletRepository, never()).saveAndFlush(any());
  }

  @Test
  void registerAgentMapsConcurrentUniqueConstraintViolationToConflict() {
    when(agentRepository.existsByTerminalId("TERM-100")).thenReturn(false);
    when(passwordService.hash(anyString())).thenReturn("hashed");
    when(agentRepository.saveAndFlush(any(AgentEntity.class)))
        .thenThrow(new DataIntegrityViolationException("duplicate terminal"));

    assertThrows(
        DomainExceptions.ConflictRequestException.class,
        () ->
            accountService.registerAgent(
                new RegisterAgentRequest("Agent One", "TERM-100", "secret123")));

    verify(walletRepository, never()).saveAndFlush(any());
  }

  @Test
  void loginAgentReturnsAccessAndRefreshTokens() {
    UUID agentId = UUID.randomUUID();
    UUID walletId = UUID.randomUUID();
    AgentEntity agent = new AgentEntity(agentId, "Agent One", "TERM-100", "hashed");

    when(agentRepository.findByTerminalId("TERM-100")).thenReturn(Optional.of(agent));
    when(passwordService.compare("secret123", "hashed")).thenReturn(true);
    when(walletRepository.findByAgentId(agentId))
        .thenReturn(
            Optional.of(new WalletEntity(walletId, WalletType.AGENT, null, agentId, null)));
    when(tokenService.generateAccessToken(agentId.toString(), "AGENT")).thenReturn("access");
    when(tokenService.generateRefreshToken(agentId.toString(), "AGENT")).thenReturn("refresh");

    AuthResponse response =
        accountService.login(new LoginRequest(" agent ", "TERM-100", "secret123"));

    assertEquals(agentId, response.accountId());
    assertEquals(walletId, response.walletId());
    assertEquals("AGENT", response.role());
    assertEquals("access", response.accessToken());
    assertEquals("refresh", response.refreshToken());
  }

  @Test
  void loginRejectsUnsupportedRole() {
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> accountService.login(new LoginRequest("ADMIN", "admin", "secret123")));
  }

  @Test
  void loginRejectsUnknownCustomerWithSameUnauthorizedResponse() {
    when(customerRepository.findByPhoneNumber("01012345678")).thenReturn(Optional.empty());

    assertThrows(
        DomainExceptions.UnauthorizedRequestException.class,
        () ->
            accountService.login(
                new LoginRequest("CUSTOMER", "01012345678", "secret123")));
  }

  @Test
  void registerCustomerMapsConcurrentUniqueConstraintViolationToConflict() {
    when(customerRepository.existsByPhoneNumber("01012345678")).thenReturn(false);
    when(passwordService.hash(anyString())).thenReturn("hashed");
    when(customerRepository.saveAndFlush(any(
            com.paylink.accounts.infrastructure.persistence.entity.CustomerEntity.class)))
        .thenThrow(new DataIntegrityViolationException("duplicate phone"));

    assertThrows(
        DomainExceptions.ConflictRequestException.class,
        () ->
            accountService.registerCustomer(
                new com.paylink.accounts.api.dto.AccountDtos.RegisterCustomerRequest(
                    "Customer One", "01012345678", "secret123")));

    verify(walletRepository, never()).saveAndFlush(any());
  }


  @Test
  void loginCustomerRejectsAccountWithoutWallet() {
    UUID customerId = UUID.randomUUID();
    com.paylink.accounts.infrastructure.persistence.entity.CustomerEntity customer =
        new com.paylink.accounts.infrastructure.persistence.entity.CustomerEntity(
            customerId, "Customer One", "01012345678", "hashed", "BASIC", "ACTIVE");
    when(customerRepository.findByPhoneNumber("01012345678"))
        .thenReturn(Optional.of(customer));
    when(passwordService.compare("secret123", "hashed")).thenReturn(true);
    when(walletRepository.findByCustomerId(customerId)).thenReturn(Optional.empty());

    assertThrows(
        DomainExceptions.NotFoundRequestException.class,
        () ->
            accountService.login(
                new LoginRequest("CUSTOMER", "01012345678", "secret123")));
  }

}
