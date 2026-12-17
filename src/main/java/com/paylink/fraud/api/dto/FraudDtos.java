package com.paylink.fraud.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/**
 * Defines FraudDtos for the PayLink module.
 */
public final class FraudDtos {
  private FraudDtos() {}

  /**
   * Defines AccountBlockRequest for the PayLink module.
   */
  public record AccountBlockRequest(
      @NotBlank @Size(max = 100) String reasonCode,
      @NotBlank @Size(max = 1000) String reason) {}

  /**
   * Defines AccountUnblockRequest for the PayLink module.
   */
  public record AccountUnblockRequest(@NotBlank @Size(max = 1000) String reason) {}

  /**
   * Defines AccountBlockResponse for the PayLink module.
   */
  public record AccountBlockResponse(
      UUID id,
      String accountType,
      UUID accountId,
      String reasonCode,
      String reason,
      Instant blockedUntil,
      boolean active) {}
}
