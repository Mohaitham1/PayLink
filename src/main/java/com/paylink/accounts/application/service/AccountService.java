package com.paylink.accounts.application.service;

import com.paylink.accounts.api.dto.AccountDtos.AuthResponse;
import com.paylink.accounts.api.dto.AccountDtos.LoginRequest;
import com.paylink.accounts.api.dto.AccountDtos.RegisterAgentRequest;
import com.paylink.accounts.api.dto.AccountDtos.RegisterAgentResponse;
import com.paylink.accounts.api.dto.AccountDtos.RegisterCustomerRequest;
import com.paylink.accounts.api.dto.AccountDtos.RegisterCustomerResponse;
import com.paylink.accounts.domain.model.WalletType;
import com.paylink.accounts.infrastructure.persistence.entity.AgentEntity;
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
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Application service that registers customers and agents and logs them in. */
@Service
public class AccountService {

  private final CustomerJpaRepository customerRepository;
  private final AgentJpaRepository agentRepository;
  private final WalletJpaRepository walletRepository;
  private final PasswordService passwordService;
  private final TokenService tokenService;
  private final AuditLogService auditLogService;
  private final PrivilegedAccountAuthProvider privilegedAuthProvider;

  /**
   * Creates the service with privileged role login disabled (primarily for unit tests).
   *
   * @param customerRepository the customer repository
   * @param agentRepository the agent repository
   * @param walletRepository the wallet repository
   * @param passwordService hashes and compares passwords
   * @param tokenService issues access and refresh tokens
   * @param auditLogService writes audit records
   */
  public AccountService(
      CustomerJpaRepository customerRepository,
      AgentJpaRepository agentRepository,
      WalletJpaRepository walletRepository,
      PasswordService passwordService,
      TokenService tokenService,
      AuditLogService auditLogService) {
    this(
        customerRepository,
        agentRepository,
        walletRepository,
        passwordService,
        tokenService,
        auditLogService,
        PrivilegedAccountAuthProvider.disabled());
  }

  /**
   * Creates the service.
   *
   * @param customerRepository the customer repository
   * @param agentRepository the agent repository
   * @param walletRepository the wallet repository
   * @param passwordService hashes and compares passwords
   * @param tokenService issues access and refresh tokens
   * @param auditLogService writes audit records
   * @param privilegedAuthProvider authenticates configured SUPPORT and ADMIN accounts
   */
  @Autowired
  public AccountService(
      CustomerJpaRepository customerRepository,
      AgentJpaRepository agentRepository,
      WalletJpaRepository walletRepository,
      PasswordService passwordService,
      TokenService tokenService,
      AuditLogService auditLogService,
      PrivilegedAccountAuthProvider privilegedAuthProvider) {
    this.customerRepository = customerRepository;
    this.agentRepository = agentRepository;
    this.walletRepository = walletRepository;
    this.passwordService = passwordService;
    this.tokenService = tokenService;
    this.auditLogService = auditLogService;
    this.privilegedAuthProvider =
        privilegedAuthProvider == null
            ? PrivilegedAccountAuthProvider.disabled()
            : privilegedAuthProvider;
  }

  /**
   * Registers a customer with BASIC verification level and one empty wallet. The customer and the
   * wallet are saved together or not at all.
   *
   * @param request the registration data
   * @return the new customer and wallet identifiers
   * @throws DomainExceptions.ConflictRequestException if the phone number is already registered
   */
  @Transactional
  public RegisterCustomerResponse registerCustomer(RegisterCustomerRequest request) {
    String phone = request.phoneNumber().trim();

    if (customerRepository.existsByPhoneNumber(phone)) {
      throw new DomainExceptions.ConflictRequestException("Phone number already registered");
    }

    UUID customerId = UUID.randomUUID();
    UUID walletId = UUID.randomUUID();

    CustomerEntity customer =
        new CustomerEntity(
            customerId,
            request.fullName().trim(),
            phone,
            passwordService.hash(request.password()),
            "BASIC",
            "ACTIVE");

    try {
      customerRepository.saveAndFlush(customer);
      walletRepository.saveAndFlush(
          new WalletEntity(walletId, WalletType.CUSTOMER, customerId, null, null));
    } catch (DataIntegrityViolationException exception) {
      throw new DomainExceptions.ConflictRequestException(
          "Phone number already registered", exception);
    }

    auditLogService.record(
        customerId + "|CUSTOMER",
        "CUSTOMER_REGISTERED",
        "CUSTOMER",
        customerId,
        null,
        "REGISTRATION",
        null,
        null);

    return new RegisterCustomerResponse(
        customerId, walletId, customer.getFullName(), customer.getPhoneNumber(), "BASIC");
  }

  /**
   * Registers an agent with one empty wallet. The agent and the wallet are saved together or not at
   * all.
   *
   * @param request the registration data
   * @return the new agent and wallet identifiers
   * @throws DomainExceptions.ConflictRequestException if the terminal id is already registered
   */
  @Transactional
  public RegisterAgentResponse registerAgent(RegisterAgentRequest request) {
    String terminalId = request.terminalId().trim();

    if (agentRepository.existsByTerminalId(terminalId)) {
      throw new DomainExceptions.ConflictRequestException("Terminal ID already registered");
    }

    UUID agentId = UUID.randomUUID();
    UUID walletId = UUID.randomUUID();

    AgentEntity agent =
        new AgentEntity(
            agentId, request.name().trim(), terminalId, passwordService.hash(request.password()));

    try {
      agentRepository.saveAndFlush(agent);
      walletRepository.saveAndFlush(
          new WalletEntity(walletId, WalletType.AGENT, null, agentId, null));
    } catch (DataIntegrityViolationException exception) {
      throw new DomainExceptions.ConflictRequestException(
          "Terminal ID already registered", exception);
    }

    auditLogService.record(
        agentId + "|AGENT", "AGENT_REGISTERED", "AGENT", agentId, null, "REGISTRATION", null, null);

    return new RegisterAgentResponse(agentId, walletId, agent.getName(), agent.getTerminalId());
  }

  /**
   * Checks the credentials and issues an access token and a refresh token. A wrong identifier and a
   * wrong password give the same answer, so nobody can find out which accounts exist.
   *
   * @param request the role (CUSTOMER, AGENT, SUPPORT, or ADMIN), the identifier and the password
   * @return the account, its wallet (when applicable) and the tokens
   * @throws DomainExceptions.UnauthorizedRequestException if the credentials are wrong
   * @throws DomainExceptions.BadRequestException if the role is invalid
   */
  @Transactional(readOnly = true)
  public AuthResponse login(LoginRequest request) {
    String role = request.role() == null ? "" : request.role().trim().toUpperCase(Locale.ROOT);

    return switch (role) {
      case "CUSTOMER" -> loginCustomer(request);
      case "AGENT" -> loginAgent(request);
      case "SUPPORT" -> loginPrivileged(Role.SUPPORT, request);
      case "ADMIN" -> loginPrivileged(Role.ADMIN, request);
      default ->
          throw new DomainExceptions.BadRequestException(
              "role must be CUSTOMER, AGENT, SUPPORT, or ADMIN");
    };
  }

  private AuthResponse loginCustomer(LoginRequest request) {
    CustomerEntity customer =
        customerRepository
            .findByPhoneNumber(request.identifier().trim())
            .filter(c -> passwordService.compare(request.password(), c.getCredentialHash()))
            .orElseThrow(AccountService::invalidCredentials);

    // A blocked customer can still log in: blocking only stops new payments (AMB-16).
    UUID walletId =
        walletRepository
            .findByCustomerId(customer.getId())
            .map(WalletEntity::getId)
            .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("Wallet not found"));

    return buildAuthResponse(customer.getId(), walletId, Role.CUSTOMER);
  }

  private AuthResponse loginAgent(LoginRequest request) {
    AgentEntity agent =
        agentRepository
            .findByTerminalId(request.identifier().trim())
            .filter(a -> passwordService.compare(request.password(), a.getCredentialHash()))
            .orElseThrow(AccountService::invalidCredentials);

    UUID walletId =
        walletRepository
            .findByAgentId(agent.getId())
            .map(WalletEntity::getId)
            .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("Wallet not found"));

    return buildAuthResponse(agent.getId(), walletId, Role.AGENT);
  }

  private AuthResponse loginPrivileged(Role role, LoginRequest request) {
    UUID accountId =
        privilegedAuthProvider
            .authenticate(role, request.identifier(), request.password())
            .orElseThrow(AccountService::invalidCredentials);
    return buildAuthResponse(accountId, null, role);
  }

  private AuthResponse buildAuthResponse(UUID accountId, UUID walletId, Role role) {
    String id = accountId.toString();
    return new AuthResponse(
        accountId,
        walletId,
        role.name(),
        tokenService.generateAccessToken(id, role.name()),
        tokenService.generateRefreshToken(id, role.name()));
  }

  private static DomainExceptions.UnauthorizedRequestException invalidCredentials() {
    return new DomainExceptions.UnauthorizedRequestException("Invalid credentials");
  }
}
