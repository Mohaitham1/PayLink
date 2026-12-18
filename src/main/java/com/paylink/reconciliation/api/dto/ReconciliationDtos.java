package com.paylink.reconciliation.api.dto;

import com.paylink.reconciliation.application.model.DailyBillerTotalsView;
import com.paylink.reconciliation.application.model.DailyBillerTotalsView.BillerDailyTotal;
import com.paylink.reconciliation.application.model.ReconciliationReportView;
import com.paylink.reconciliation.application.model.ReconciliationReportView.DifferenceView;
import com.paylink.reconciliation.domain.model.DifferenceReviewStatus;
import com.paylink.reconciliation.domain.model.DifferenceType;
import com.paylink.reconciliation.domain.model.SettlementFileStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Request and response DTOs exposed by the Reconciliation API. */
public final class ReconciliationDtos {

  private ReconciliationDtos() {}

  /** Request to ingest and reconcile a biller's daily settlement file (CSV or structured lines). */
  public record ReconcileSettlementRequest(
      @NotNull UUID billerId,
      @NotNull LocalDate businessDate,
      @NotBlank @Size(max = 255) String fileName,
      String rawContent,
      @Valid List<SettlementLineDto> lines) {}

  /** Structured settlement line input item. */
  public record SettlementLineDto(
      @Size(max = 100) String paylinkReference,
      @Size(max = 150) String billerReference,
      @NotNull @DecimalMin("0.00") BigDecimal amount,
      @Size(max = 30) String billerStatus) {}

  /** Optional request body to trigger nightly reconciliation for a specific business date. */
  public record NightlyRunRequest(LocalDate businessDate) {}

  /** Request to review/resolve a flagged reconciliation discrepancy. */
  public record ReviewDifferenceRequest(
      @NotNull DifferenceReviewStatus reviewStatus,
      @NotBlank @Size(min = 5, max = 1000) String note) {}

  /** Response summarizing a reconciled settlement file and its discrepancies. */
  public record SettlementReportResponse(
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
      List<DifferenceResponse> differences) {

    /** Maps an application {@link ReconciliationReportView} to the API response DTO. */
    public static SettlementReportResponse from(ReconciliationReportView view) {
      return new SettlementReportResponse(
          view.settlementFileId(),
          view.billerId(),
          view.billerCode(),
          view.billerName(),
          view.businessDate(),
          view.fileName(),
          view.status(),
          view.totalLines(),
          view.matchedCount(),
          view.differenceCount(),
          view.createdAt(),
          view.completedAt(),
          view.differences().stream().map(DifferenceResponse::from).toList());
    }
  }

  /** Response describing a single reconciliation discrepancy. */
  public record DifferenceResponse(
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

    /** Maps an application {@link DifferenceView} to the API response DTO. */
    public static DifferenceResponse from(DifferenceView view) {
      return new DifferenceResponse(
          view.id(),
          view.settlementFileId(),
          view.paymentId(),
          view.paylinkReference(),
          view.billerReference(),
          view.differenceType(),
          view.paylinkAmount(),
          view.settlementAmount(),
          view.reviewStatus(),
          view.note(),
          view.reviewedBy(),
          view.reviewedAt(),
          view.createdAt());
    }
  }

  /** Response containing daily totals separated per biller (FR-28). */
  public record DailyBillerTotalsResponse(
      LocalDate businessDate, List<BillerDailyTotalResponse> billers) {

    /** Maps an application {@link DailyBillerTotalsView} to the API response DTO. */
    public static DailyBillerTotalsResponse from(DailyBillerTotalsView view) {
      return new DailyBillerTotalsResponse(
          view.businessDate(),
          view.billers().stream().map(BillerDailyTotalResponse::from).toList());
    }
  }

  /** Financial metrics for a single biller on a given day. */
  public record BillerDailyTotalResponse(
      UUID billerId,
      String billerCode,
      String billerName,
      long completedCount,
      BigDecimal completedBillAmount,
      BigDecimal feesEarned,
      BigDecimal commissionsPaid,
      long failureCount,
      BigDecimal failedAmount) {

    /** Maps a {@link BillerDailyTotal} to the API response DTO. */
    public static BillerDailyTotalResponse from(BillerDailyTotal total) {
      return new BillerDailyTotalResponse(
          total.billerId(),
          total.billerCode(),
          total.billerName(),
          total.completedCount(),
          total.completedBillAmount(),
          total.feesEarned(),
          total.commissionsPaid(),
          total.failureCount(),
          total.failedAmount());
    }
  }
}
