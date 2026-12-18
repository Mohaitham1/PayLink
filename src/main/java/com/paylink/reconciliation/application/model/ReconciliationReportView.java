package com.paylink.reconciliation.application.model;

import com.paylink.reconciliation.domain.model.DifferenceReviewStatus;
import com.paylink.reconciliation.domain.model.DifferenceType;
import com.paylink.reconciliation.domain.model.ReconciliationDifference;
import com.paylink.reconciliation.domain.model.SettlementFile;
import com.paylink.reconciliation.domain.model.SettlementFileStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Immutable reconciliation report summary and discrepancy list returned by Reconciliation. */
public record ReconciliationReportView(
    UUID settlementFileId,
    UUID billerId,
    String billerCode,
    String billerName,
    LocalDate businessDate,
    String fileName,
    SettlementFileStatus status,
    int totalLines,
    int matchedCount,
    int differenceCount,
    Instant createdAt,
    Instant completedAt,
    List<DifferenceView> differences) {

  /** Converts a persisted file and its differences into a report view. */
  public static ReconciliationReportView from(
      SettlementFile file,
      String billerCode,
      String billerName,
      List<ReconciliationDifference> differences) {
    return new ReconciliationReportView(
        file.id(),
        file.billerId(),
        billerCode,
        billerName,
        file.businessDate(),
        file.fileName(),
        file.status(),
        file.totalLines(),
        file.matchedCount(),
        file.differenceCount(),
        file.createdAt(),
        file.completedAt(),
        differences.stream().map(DifferenceView::from).toList());
  }

  /** Immutable discrepancy view. */
  public record DifferenceView(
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

    /** Maps domain discrepancy to view. */
    public static DifferenceView from(ReconciliationDifference difference) {
      return new DifferenceView(
          difference.id(),
          difference.settlementFileId(),
          difference.paymentId(),
          difference.paylinkReference(),
          difference.billerReference(),
          difference.differenceType(),
          difference.paylinkAmount(),
          difference.settlementAmount(),
          difference.reviewStatus(),
          difference.note(),
          difference.reviewedBy(),
          difference.reviewedAt(),
          difference.createdAt());
    }
  }
}
