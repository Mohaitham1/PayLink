package com.paylink.reconciliation.api.controller;

import com.paylink.reconciliation.api.dto.ReconciliationDtos.DailyBillerTotalsResponse;
import com.paylink.reconciliation.api.dto.ReconciliationDtos.DifferenceResponse;
import com.paylink.reconciliation.api.dto.ReconciliationDtos.NightlyRunRequest;
import com.paylink.reconciliation.api.dto.ReconciliationDtos.ReconcileSettlementRequest;
import com.paylink.reconciliation.api.dto.ReconciliationDtos.ReviewDifferenceRequest;
import com.paylink.reconciliation.api.dto.ReconciliationDtos.SettlementReportResponse;
import com.paylink.reconciliation.application.model.ReconciliationReportView;
import com.paylink.reconciliation.application.service.DailyBillerReportService;
import com.paylink.reconciliation.application.service.ReconciliationService;
import com.paylink.reconciliation.domain.model.DifferenceReviewStatus;
import com.paylink.reconciliation.domain.model.SettlementLineInput;
import com.paylink.shared.api.ApiSuccessResponse;
import com.paylink.shared.security.annotation.Authenticated;
import com.paylink.shared.security.annotation.AuthorizedRole;
import com.paylink.shared.security.enums.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** REST endpoints for settlement reconciliation, difference review, and daily biller totals. */
@RestController
@RequestMapping("/api/v1/reconciliation")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Reconciliation")
public class ReconciliationController {

  private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

  private final ReconciliationService reconciliationService;
  private final DailyBillerReportService dailyBillerReportService;

  /** Creates the controller. */
  public ReconciliationController(
      ReconciliationService reconciliationService,
      DailyBillerReportService dailyBillerReportService) {
    this.reconciliationService =
        Objects.requireNonNull(reconciliationService, "reconciliationService must not be null");
    this.dailyBillerReportService =
        Objects.requireNonNull(
            dailyBillerReportService, "dailyBillerReportService must not be null");
  }

  /** Ingests and reconciles a biller settlement file (CSV or structured lines). */
  @Operation(
      summary = "Reconcile settlement file",
      description =
          "Ingests a biller settlement file, resolves Unknown payments present or absent from the "
              + "file, and flags discrepancies for Support review.")
  @ApiResponses({
    @ApiResponse(responseCode = "201", description = "Settlement file reconciled"),
    @ApiResponse(responseCode = "400", description = "Invalid settlement payload"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Support or Admin role required"),
    @ApiResponse(responseCode = "404", description = "Biller not found")
  })
  @PostMapping("/settlement-files")
  @Authenticated
  @AuthorizedRole({Role.SUPPORT, Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<SettlementReportResponse>> reconcileSettlementFile(
      @Valid @RequestBody ReconcileSettlementRequest body, HttpServletRequest request) {
    List<SettlementLineInput> structuredLines =
        body.lines() == null
            ? List.of()
            : body.lines().stream()
                .map(
                    line ->
                        new SettlementLineInput(
                            line.paylinkReference(),
                            line.billerReference(),
                            line.amount(),
                            line.billerStatus()))
                .toList();
    ReconciliationReportView report =
        reconciliationService.reconcileSettlementFile(
            body.billerId(),
            body.businessDate(),
            body.fileName(),
            body.rawContent(),
            structuredLines,
            actor(request));
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(
            new ApiSuccessResponse<>(
                "Settlement file reconciled",
                201,
                SettlementReportResponse.from(report),
                null));
  }

  /** Triggers reconciliation for a business date (defaults to yesterday Africa/Cairo). */
  @Operation(
      summary = "Run daily reconciliation",
      description =
          "Processes pending settlement files for the specified business date and flags missing "
              + "settlement files.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Reconciliation run completed"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Support or Admin role required")
  })
  @PostMapping("/runs")
  @Authenticated
  @AuthorizedRole({Role.SUPPORT, Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<List<SettlementReportResponse>>> runDailyReconciliation(
      @RequestBody(required = false) NightlyRunRequest body, HttpServletRequest request) {
    LocalDate targetDate =
        (body == null || body.businessDate() == null)
            ? LocalDate.now(CAIRO).minusDays(1)
            : body.businessDate();
    List<SettlementReportResponse> reports =
        reconciliationService.runNightlyReconciliation(targetDate, actor(request)).stream()
            .map(SettlementReportResponse::from)
            .toList();
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Daily reconciliation completed", 200, reports, null));
  }

  /** Lists reconciliation reports optionally filtered by business date and biller. */
  @Operation(summary = "List reconciliation reports")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Reconciliation reports retrieved"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Support or Admin role required")
  })
  @GetMapping("/reports")
  @Authenticated
  @AuthorizedRole({Role.SUPPORT, Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<List<SettlementReportResponse>>> listReports(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate businessDate,
      @RequestParam(required = false) UUID billerId) {
    List<SettlementReportResponse> reports =
        reconciliationService.listReports(businessDate, billerId).stream()
            .map(SettlementReportResponse::from)
            .toList();
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Reconciliation reports retrieved", 200, reports, null));
  }

  /** Retrieves a single reconciliation report by settlement file identifier. */
  @Operation(summary = "Get reconciliation report")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Reconciliation report retrieved"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Support or Admin role required"),
    @ApiResponse(responseCode = "404", description = "Report not found")
  })
  @GetMapping("/reports/{settlementFileId}")
  @Authenticated
  @AuthorizedRole({Role.SUPPORT, Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<SettlementReportResponse>> getReport(
      @PathVariable UUID settlementFileId) {
    SettlementReportResponse report =
        SettlementReportResponse.from(reconciliationService.getReport(settlementFileId));
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Reconciliation report retrieved", 200, report, null));
  }

  /** Lists reconciliation discrepancies optionally filtered by settlement file or review status. */
  @Operation(summary = "List reconciliation differences")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Reconciliation differences retrieved"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Support or Admin role required")
  })
  @GetMapping("/differences")
  @Authenticated
  @AuthorizedRole({Role.SUPPORT, Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<List<DifferenceResponse>>> listDifferences(
      @RequestParam(required = false) UUID settlementFileId,
      @RequestParam(required = false) DifferenceReviewStatus reviewStatus) {
    List<DifferenceResponse> differences =
        reconciliationService.listDifferences(settlementFileId, reviewStatus).stream()
            .map(DifferenceResponse::from)
            .toList();
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Reconciliation differences retrieved", 200, differences, null));
  }

  /** Updates the review status of a reconciliation difference with an audited note. */
  @Operation(summary = "Review reconciliation difference")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Reconciliation difference updated"),
    @ApiResponse(responseCode = "400", description = "Invalid review status or note"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Support or Admin role required"),
    @ApiResponse(responseCode = "404", description = "Difference not found")
  })
  @PatchMapping("/differences/{differenceId}")
  @Authenticated
  @AuthorizedRole({Role.SUPPORT, Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<DifferenceResponse>> reviewDifference(
      @PathVariable UUID differenceId,
      @Valid @RequestBody ReviewDifferenceRequest body,
      HttpServletRequest request) {
    DifferenceResponse updated =
        DifferenceResponse.from(
            reconciliationService.reviewDifference(
                differenceId, body.reviewStatus(), body.note(), actor(request)));
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Reconciliation difference updated", 200, updated, null));
  }

  /** Returns daily payment totals, fees, commissions, and failures per biller (FR-28). */
  @Operation(
      summary = "Get daily totals per biller",
      description =
          "Returns daily completed payment totals, fees earned, commissions paid, and failures "
              + "broken down per biller.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Daily biller totals retrieved"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Admin role required")
  })
  @GetMapping("/daily-totals")
  @Authenticated
  @AuthorizedRole({Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<DailyBillerTotalsResponse>> getDailyTotals(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate businessDate) {
    LocalDate targetDate = businessDate == null ? LocalDate.now(CAIRO) : businessDate;
    DailyBillerTotalsResponse response =
        DailyBillerTotalsResponse.from(dailyBillerReportService.getDailyTotals(targetDate));
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Daily biller totals retrieved", 200, response, null));
  }

  private static String actor(HttpServletRequest request) {
    return request.getAttribute("userId") + "|" + request.getAttribute("role");
  }
}
