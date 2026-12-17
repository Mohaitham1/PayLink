package com.paylink.fraud.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class FraudDtos {
  private FraudDtos() {}

  public record AccountBlockRequest(
      @NotBlank @Size(max = 100) String reasonCode,
      @NotBlank @Size(max = 1000) String reason) {}

  public record AccountUnblockRequest(@NotBlank @Size(max = 1000) String reason) {}

  public record AccountBlockResponse(
      UUID id,
      String accountType,
      UUID accountId,
      String reasonCode,
      String reason,
      Instant blockedUntil,
      boolean active) {}
}
