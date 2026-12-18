package com.paylink.reconciliation.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Domain model representing an ingested biller settlement file and its reconciliation summary. */
public record SettlementFile(
    UUID id,
    UUID billerId,
    LocalDate businessDate,
    String fileName,
    String contentHash,
    SettlementFileStatus status,
    int totalLines,
    int matchedCount,
    int differenceCount,
    Instant createdAt,
    Instant completedAt) {

  /** Validates invariants. */
  public SettlementFile {
    Objects.requireNonNull(id, "id must not be null");
    Objects.requireNonNull(billerId, "billerId must not be null");
    Objects.requireNonNull(businessDate, "businessDate must not be null");
    if (fileName == null || fileName.isBlank()) {
      throw new IllegalArgumentException("fileName must not be blank");
    }
    fileName = fileName.trim();
    Objects.requireNonNull(status, "status must not be null");
    Objects.requireNonNull(createdAt, "createdAt must not be null");
  }
}
