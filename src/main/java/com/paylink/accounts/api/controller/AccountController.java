package com.paylink.accounts.api.controller;

import com.paylink.accounts.api.dto.AccountDtos.AuthResponse;
import com.paylink.accounts.api.dto.AccountDtos.LoginRequest;
import com.paylink.accounts.api.dto.AccountDtos.RegisterAgentRequest;
import com.paylink.accounts.api.dto.AccountDtos.RegisterAgentResponse;
import com.paylink.accounts.api.dto.AccountDtos.RegisterCustomerRequest;
import com.paylink.accounts.api.dto.AccountDtos.RegisterCustomerResponse;
import com.paylink.accounts.application.service.AccountService;
import com.paylink.shared.api.ApiSuccessResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST controller for registration and login. These endpoints are public. */
@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

  private final AccountService accountService;

  public AccountController(AccountService accountService) {
    this.accountService = accountService;
  }

  /**
   * Registers a customer with BASIC verification level and an empty wallet.
   *
   * @param request the registration data
   * @return 201 with the new customer and wallet identifiers
   */
  @Operation(
      summary = "Register a customer",
      description = "Creates a BASIC customer account and an empty wallet.")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Customer registered successfully"),
      @ApiResponse(responseCode = "400", description = "Invalid registration data"),
      @ApiResponse(responseCode = "409", description = "Customer already exists")
  })
  @PostMapping("/customers")
  public ResponseEntity<ApiSuccessResponse<RegisterCustomerResponse>> registerCustomer(
      @Valid @RequestBody RegisterCustomerRequest request) {
    RegisterCustomerResponse data = accountService.registerCustomer(request);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(new ApiSuccessResponse<>("Customer registered successfully", 201, data, null));
  }

  /**
   * Registers an agent with an empty wallet.
   *
   * @param request the registration data
   * @return 201 with the new agent and wallet identifiers
   */
  @Operation(
      summary = "Register an agent",
      description = "Creates an agent account and an empty wallet.")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Agent registered successfully"),
      @ApiResponse(responseCode = "400", description = "Invalid registration data"),
      @ApiResponse(responseCode = "409", description = "Agent already exists")
  })
  @PostMapping("/agents")
  public ResponseEntity<ApiSuccessResponse<RegisterAgentResponse>> registerAgent(
      @Valid @RequestBody RegisterAgentRequest request) {
    RegisterAgentResponse data = accountService.registerAgent(request);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(new ApiSuccessResponse<>("Agent registered successfully", 201, data, null));
  }

  /**
   * Logs a customer, agent, support, or admin account in.
   *
   * @param request the role, identifier and password
   * @return 200 with the access and refresh tokens
   */
  @Operation(
      summary = "Login",
      description =
          "Authenticates a customer, agent, support, or admin account and returns access and"
              + " refresh tokens.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Login successful"),
      @ApiResponse(responseCode = "400", description = "Invalid login data"),
      @ApiResponse(responseCode = "401", description = "Invalid credentials")
  })
  @PostMapping("/login")
  public ResponseEntity<ApiSuccessResponse<AuthResponse>> login(
      @Valid @RequestBody LoginRequest request) {
    AuthResponse data = accountService.login(request);
    return ResponseEntity.ok(new ApiSuccessResponse<>("Login successful", 200, data, null));
  }
}
