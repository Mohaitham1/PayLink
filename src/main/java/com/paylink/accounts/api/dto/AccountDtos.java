package com.paylink.accounts.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Groups the request and response DTOs exposed by the accounts module. */
public final class AccountDtos {

  private AccountDtos() {}

  /** Request body to log in. */
  public record LoginRequest(
      @NotBlank String role, @NotBlank String identifier, @NotBlank String password) {

    @Override
    public String toString() {
      return "LoginRequest[role=" + role + ", identifier=" + identifier + "]";
    }
  }

  /** Request body to register a customer. A role cannot be sent: it is always CUSTOMER. */
  public record RegisterCustomerRequest(
      @NotBlank @Size(max = 150) String fullName,
      @NotBlank
          @Pattern(
              regexp = "^01[0125][0-9]{8}$",
              message =
                  "must be an Egyptian mobile number: 11 digits starting 010, 011, 012 or 015")
          String phoneNumber,
      @NotBlank
          @Size(min = 8, max = 72, message = "must be between 8 and 72 characters")
          @Pattern(
              regexp = "^(?=.*[A-Za-z])(?=.*[0-9]).+$",
              message = "must contain at least one letter and one digit")
          String password) {

    @Override
    public String toString() {
      return "RegisterCustomerRequest[fullName=" + fullName + ", phoneNumber=" + phoneNumber + "]";
    }
  }

  /** Response body after a successful customer registration. */
  public record RegisterCustomerResponse(
      UUID customerId,
      UUID walletId,
      String fullName,
      String phoneNumber,
      String verificationLevel) {}

  /** Request body to register an agent. */
  public record RegisterAgentRequest(
      @NotBlank @Size(max = 150) String name,
      @NotBlank @Size(max = 100) String terminalId,
      @NotBlank @Size(min = 8, max = 72, message = "must be between 8 and 72 characters")
          String password) {

    @Override
    public String toString() {
      return "RegisterAgentRequest[name=" + name + ", terminalId=" + terminalId + "]";
    }
  }

  /** Response body after a successful agent registration. */
  public record RegisterAgentResponse(
      UUID agentId, UUID walletId, String name, String terminalId) {}

  /** Response body after a successful login. */
  public record AuthResponse(
      UUID accountId, UUID walletId, String role, String accessToken, String refreshToken) {

    @Override
    public String toString() {
      return "AuthResponse[accountId=" + accountId + ", role=" + role + "]";
    }
  }

  /** Response body describing the balances of a wallet. */
  public record WalletBalanceResponse(
      UUID walletId,
      BigDecimal availableBalance,
      BigDecimal heldBalance,
      BigDecimal totalBalance) {}

  /** Request body to top up a wallet. */
  public record TopUpRequest(
      @NotNull
          @DecimalMin(value = "0.01", message = "amount must be greater than 0")
          @Digits(integer = 17, fraction = 2)
          BigDecimal amount) {}

  /** Response after a successful top-up. */
  public record TopUpResponse(
      UUID walletId,
      UUID ledgerEntryId,
      BigDecimal amount,
      BigDecimal availableBalance,
      BigDecimal heldBalance,
      BigDecimal totalBalance) {}

  /** Request body to place a hold on wallet funds. */
  public record HoldRequest(
      @NotNull UUID paymentId,
      @NotNull
          @DecimalMin(value = "0.01", message = "amount must be greater than 0")
          @Digits(integer = 17, fraction = 2)
          BigDecimal amount) {}

  /** Response describing a wallet hold operation. */
  public record HoldResponse(
      UUID holdId,
      UUID walletId,
      UUID paymentId,
      BigDecimal amount,
      String status,
      Instant createdAt,
      Instant updatedAt) {}


  /** One ledger row in wallet history. */
  public record LedgerEntryResponse(
      UUID id,
      String bucket,
      BigDecimal amount,
      String entryType,
      String actor,
      String reason,
      Instant createdAt) {}


}
