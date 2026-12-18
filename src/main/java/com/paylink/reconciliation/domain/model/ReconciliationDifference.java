package com.paylink.reconciliation.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Domain model representing a detected reconciliation discrepancy awaiting support review. */
public record ReconciliationDifference(
    UUID id,
    UUID settlementFileId,
    UUID paymentId,
    String paylinkReference,
    String billerReference,
    DifferenceType differenceType,
    BigDecimal paylinkAmount,
    BigDecimal settlementAmount,
    DifferenceReviewStatus reviewStatus,
    String note,
    String reviewedBy,
    Instant reviewedAt,
    Instant createdAt) {

  /** Validates invariants. */
  public ReconciliationDifference {
    Objects.requireNonNull(id, "id must not be null");
    Objects.requireNonNull(settlementFileId, "settlementFileId must not be null");
    Objects.requireNonNull(differenceType, "differenceType must not be null");
    Objects.requireNonNull(reviewStatus, "reviewStatus must not be null");
    Objects.requireNonNull(createdAt, "createdAt must not be null");
  }
}
