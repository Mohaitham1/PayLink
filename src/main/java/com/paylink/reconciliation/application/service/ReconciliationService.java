package com.paylink.reconciliation.application.service;

import com.paylink.payments.application.port.ReconciliationPaymentPort;
import com.paylink.payments.application.port.ReconciliationPaymentPort.PaymentSummary;
import com.paylink.reconciliation.application.model.ReconciliationReportView;
import com.paylink.reconciliation.application.model.ReconciliationReportView.DifferenceView;
import com.paylink.reconciliation.application.port.BillerQueryPort;
import com.paylink.reconciliation.application.port.BillerQueryPort.BillerInfo;
import com.paylink.reconciliation.application.port.ReconciliationRepository;
import com.paylink.reconciliation.application.port.SettlementFileParser;
import com.paylink.reconciliation.domain.model.DifferenceReviewStatus;
import com.paylink.reconciliation.domain.model.DifferenceType;
import com.paylink.reconciliation.domain.model.ReconciliationDifference;
import com.paylink.reconciliation.domain.model.SettlementFile;
import com.paylink.reconciliation.domain.model.SettlementFileStatus;
import com.paylink.reconciliation.domain.model.SettlementLineInput;
import com.paylink.reconciliation.domain.model.SettlementMatchingEngine;
import com.paylink.reconciliation.domain.model.SettlementMatchingEngine.ComparisonResult;
import com.paylink.reconciliation.domain.model.SettlementMatchingEngine.DetectedDifference;
import com.paylink.reconciliation.domain.model.SettlementMatchingEngine.PaymentRecord;
import com.paylink.reconciliation.domain.model.SettlementMatchingEngine.UnknownResolution;
import com.paylink.shared.audit.service.AuditLogService;
import com.paylink.shared.exception.DomainExceptions;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service orchestrating settlement file ingestion, payment-to-settlement
 * matching, {@code Unknown} payment resolution via {@link ReconciliationPaymentPort}, discrepancy
 * persistence, and support review workflows (FR-26 / US-26).
 */
@Service
public class ReconciliationService {

  private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");
  private static final String SYSTEM_ACTOR = "SYSTEM|RECONCILIATION";

  private final ReconciliationRepository repository;
  private final BillerQueryPort billerQueryPort;
  private final ReconciliationPaymentPort paymentPort;
  private final SettlementFileParser fileParser;
  private final AuditLogService auditLogService;
  private final SettlementMatchingEngine matchingEngine;
  private final Clock clock;

  /** Creates the service with UTC clock and default matching engine. */
  @Autowired
  public ReconciliationService(
      ReconciliationRepository repository,
      BillerQueryPort billerQueryPort,
      ReconciliationPaymentPort paymentPort,
      SettlementFileParser fileParser,
      AuditLogService auditLogService) {
    this(
        repository,
        billerQueryPort,
        paymentPort,
        fileParser,
        auditLogService,
        new SettlementMatchingEngine(),
        Clock.systemUTC());
  }

  /** Creates the service with explicit matching engine and clock for testing. */
  public ReconciliationService(
      ReconciliationRepository repository,
      BillerQueryPort billerQueryPort,
      ReconciliationPaymentPort paymentPort,
      SettlementFileParser fileParser,
      AuditLogService auditLogService,
      SettlementMatchingEngine matchingEngine,
      Clock clock) {
    this.repository = Objects.requireNonNull(repository, "repository must not be null");
    this.billerQueryPort =
        Objects.requireNonNull(billerQueryPort, "billerQueryPort must not be null");
    this.paymentPort = Objects.requireNonNull(paymentPort, "paymentPort must not be null");
    this.fileParser = Objects.requireNonNull(fileParser, "fileParser must not be null");
    this.auditLogService =
        Objects.requireNonNull(auditLogService, "auditLogService must not be null");
    this.matchingEngine = Objects.requireNonNull(matchingEngine, "matchingEngine must not be null");
    this.clock = Objects.requireNonNull(clock, "clock must not be null");
  }

  /**
   * Ingests and reconciles a biller settlement file idempotently. Re-submitting the identical
   * content for the same biller and business date returns the existing completed report.
   */
  @Transactional
  public ReconciliationReportView reconcileSettlementFile(
      UUID billerId,
      LocalDate businessDate,
      String fileName,
      String rawContent,
      List<SettlementLineInput> structuredLines,
      String actor) {
    Objects.requireNonNull(billerId, "billerId must not be null");
    Objects.requireNonNull(businessDate, "businessDate must not be null");
    if (fileName == null || fileName.isBlank()) {
      throw new DomainExceptions.BadRequestException("fileName must not be blank");
    }

    BillerInfo biller =
        billerQueryPort
            .findBillerById(billerId)
            .orElseThrow(
                () -> new DomainExceptions.NotFoundRequestException("BILLER_NOT_FOUND"));

    List<SettlementLineInput> lines = resolveLines(rawContent, structuredLines);
    String contentHash = computeContentHash(billerId, businessDate, rawContent, lines);

    Optional<SettlementFile> existing =
        repository.findFileByBillerAndDateAndHash(billerId, businessDate, contentHash);
    if (existing.isPresent()) {
      SettlementFile file = existing.get();
      if (file.status() == SettlementFileStatus.COMPLETED) {
        List<ReconciliationDifference> diffs = repository.findDifferencesByFileId(file.id(), null);
        return ReconciliationReportView.from(file, biller.code(), biller.name(), diffs);
      }
      if (file.status() == SettlementFileStatus.RECEIVED) {
        return executeComparison(file, biller, lines, actor);
      }
      throw new DomainExceptions.ConflictRequestException(
          "Settlement file is already in status " + file.status());
    }

    Instant now = clock.instant();
    SettlementFile created =
        repository.saveFile(
            new SettlementFile(
                UUID.randomUUID(),
                billerId,
                businessDate,
                fileName.trim(),
                contentHash,
                SettlementFileStatus.PROCESSING,
                lines.size(),
                0,
                0,
                now,
                null));
    repository.saveLines(created.id(), lines);
    return executeComparison(created, biller, lines, actor);
  }

  /**
   * Executes nightly reconciliation for {@code businessDate}: processes any {@code RECEIVED} files
   * and flags missing settlement files for billers that had active PayLink transactions on that
   * day without touching {@code Unknown} holds (AMB-19).
   */
  @Transactional
  public List<ReconciliationReportView> runNightlyReconciliation(
      LocalDate businessDate, String actor) {
    Objects.requireNonNull(businessDate, "businessDate must not be null");
    String effectiveActor = normalizeActor(actor);

    List<BillerInfo> billers = billerQueryPort.listAllBillers();
    List<ReconciliationReportView> reports = new java.util.ArrayList<>();

    for (BillerInfo biller : billers) {
      List<SettlementFile> files = repository.findFiles(businessDate, biller.id(), null);
      if (files.isEmpty()) {
        List<PaymentSummary> dayPayments = loadDayPayments(biller, businessDate);
        boolean hasRelevantPayments =
            dayPayments.stream()
                .anyMatch(
                    p ->
                        "Completed".equalsIgnoreCase(p.status())
                            || "Unknown".equalsIgnoreCase(p.status()));
        if (hasRelevantPayments) {
          reports.add(
              recordMissingSettlementFile(biller, businessDate, dayPayments, effectiveActor));
        }
        continue;
      }

      for (SettlementFile file : files) {
        if (file.status() == SettlementFileStatus.RECEIVED) {
          List<SettlementLineInput> storedLines = repository.findLinesByFileId(file.id());
          reports.add(executeComparison(file, biller, storedLines, effectiveActor));
        } else if (file.status() == SettlementFileStatus.COMPLETED) {
          List<ReconciliationDifference> diffs =
              repository.findDifferencesByFileId(file.id(), null);
          reports.add(ReconciliationReportView.from(file, biller.code(), biller.name(), diffs));
        }
      }
    }

    return List.copyOf(reports);
  }

  /** Returns a single reconciliation report with all detected differences. */
  @Transactional(readOnly = true)
  public ReconciliationReportView getReport(UUID settlementFileId) {
    SettlementFile file =
        repository
            .findFileById(settlementFileId)
            .orElseThrow(
                () ->
                    new DomainExceptions.NotFoundRequestException(
                        "Settlement file report not found"));
    BillerInfo biller = resolveBillerOrFallback(file.billerId());
    List<ReconciliationDifference> diffs = repository.findDifferencesByFileId(file.id(), null);
    return ReconciliationReportView.from(file, biller.code(), biller.name(), diffs);
  }

  /** Lists reconciliation reports optionally filtered by business date and biller. */
  @Transactional(readOnly = true)
  public List<ReconciliationReportView> listReports(LocalDate businessDate, UUID billerId) {
    return repository.findFiles(businessDate, billerId, null).stream()
        .map(
            file -> {
              BillerInfo biller = resolveBillerOrFallback(file.billerId());
              List<ReconciliationDifference> diffs =
                  repository.findDifferencesByFileId(file.id(), null);
              return ReconciliationReportView.from(file, biller.code(), biller.name(), diffs);
            })
        .toList();
  }

  /** Lists discrepancies optionally filtered by settlement file and review status. */
  @Transactional(readOnly = true)
  public List<DifferenceView> listDifferences(
      UUID settlementFileId, DifferenceReviewStatus status) {
    return repository.findDifferencesByFileId(settlementFileId, status).stream()
        .map(DifferenceView::from)
        .toList();
  }

  /** Marks a reconciliation difference as acknowledged or resolved with a mandatory audit note. */
  @Transactional
  public DifferenceView reviewDifference(
      UUID differenceId, DifferenceReviewStatus targetStatus, String note, String actor) {
    Objects.requireNonNull(differenceId, "differenceId must not be null");
    Objects.requireNonNull(targetStatus, "targetStatus must not be null");
    if (targetStatus == DifferenceReviewStatus.PENDING) {
      throw new DomainExceptions.BadRequestException("Cannot transition review status to PENDING");
    }
    if (note == null || note.trim().length() < 5) {
      throw new DomainExceptions.BadRequestException(
          "A review note of at least 5 characters is required");
    }

    ReconciliationDifference existing =
        repository
            .findDifferenceById(differenceId)
            .orElseThrow(
                () ->
                    new DomainExceptions.NotFoundRequestException(
                        "Reconciliation difference not found"));

    Instant now = clock.instant();
    String effectiveActor = normalizeActor(actor);
    ReconciliationDifference updated =
        new ReconciliationDifference(
            existing.id(),
            existing.settlementFileId(),
            existing.paymentId(),
            existing.paylinkReference(),
            existing.billerReference(),
            existing.differenceType(),
            existing.paylinkAmount(),
            existing.settlementAmount(),
            targetStatus,
            note.trim(),
            effectiveActor,
            now,
            existing.createdAt());
    ReconciliationDifference saved = repository.saveDifference(updated);

    auditLogService.record(
        effectiveActor,
        "RECONCILIATION_DIFFERENCE_REVIEWED",
        "RECONCILIATION_DIFFERENCE",
        saved.id(),
        saved.paylinkAmount() != null ? saved.paylinkAmount() : saved.settlementAmount(),
        "RECONCILIATION_REVIEW",
        note.trim(),
        null);

    return DifferenceView.from(saved);
  }

  private ReconciliationReportView executeComparison(
      SettlementFile file, BillerInfo biller, List<SettlementLineInput> lines, String actor) {
    String effectiveActor = normalizeActor(actor);
    List<PaymentSummary> dayPayments = loadDayPayments(biller, file.businessDate());

    List<PaymentRecord> paymentRecords =
        dayPayments.stream()
            .map(
                p ->
                    new PaymentRecord(
                        p.paymentId(),
                        p.reference(),
                        p.billerReference(),
                        p.billAmount(),
                        p.status()))
            .toList();

    ComparisonResult comparison = matchingEngine.compare(paymentRecords, lines);

    for (UnknownResolution resolution : comparison.unknownResolutions()) {
      paymentPort.resolveUnknownPayment(
          resolution.paymentId(),
          resolution.paid(),
          resolution.reasonCode(),
          SYSTEM_ACTOR);
    }

    Instant now = clock.instant();
    List<ReconciliationDifference> diffEntities =
        comparison.differences().stream()
            .map(diff -> toDifferenceEntity(file.id(), diff, now))
            .toList();
    List<ReconciliationDifference> savedDiffs =
        diffEntities.isEmpty() ? List.of() : repository.saveDifferences(diffEntities);

    SettlementFile completed =
        repository.saveFile(
            new SettlementFile(
                file.id(),
                file.billerId(),
                file.businessDate(),
                file.fileName(),
                file.contentHash(),
                SettlementFileStatus.COMPLETED,
                lines.size(),
                comparison.matchedCount(),
                savedDiffs.size(),
                file.createdAt(),
                now));

    auditLogService.record(
        effectiveActor,
        "RECONCILIATION_COMPLETED",
        "SETTLEMENT_FILE",
        completed.id(),
        null,
        "RECONCILIATION_RUN",
        isPrivileged(effectiveActor)
            ? "Reconciled settlement file " + completed.fileName()
            : null,
        null);

    return ReconciliationReportView.from(completed, biller.code(), biller.name(), savedDiffs);
  }

  private ReconciliationReportView recordMissingSettlementFile(
      BillerInfo biller,
      LocalDate businessDate,
      List<PaymentSummary> dayPayments,
      String actor) {
    Instant now = clock.instant();
    String fileName = "MISSING-" + biller.code() + "-" + businessDate + ".marker";
    String hash = sha256("MISSING|" + biller.id() + "|" + businessDate);

    Optional<SettlementFile> existing =
        repository.findFileByBillerAndDateAndHash(biller.id(), businessDate, hash);
    if (existing.isPresent()) {
      List<ReconciliationDifference> diffs =
          repository.findDifferencesByFileId(existing.get().id(), null);
      return ReconciliationReportView.from(existing.get(), biller.code(), biller.name(), diffs);
    }

    List<PaymentSummary> unresolvedOrCompleted =
        dayPayments.stream()
            .filter(
                p ->
                    "Completed".equalsIgnoreCase(p.status())
                        || "Unknown".equalsIgnoreCase(p.status()))
            .toList();

    SettlementFile file =
        repository.saveFile(
            new SettlementFile(
                UUID.randomUUID(),
                biller.id(),
                businessDate,
                fileName,
                hash,
                SettlementFileStatus.COMPLETED,
                0,
                0,
                unresolvedOrCompleted.size(),
                now,
                now));

    List<ReconciliationDifference> differences =
        unresolvedOrCompleted.stream()
            .map(
                p ->
                    new ReconciliationDifference(
                        UUID.randomUUID(),
                        file.id(),
                        p.paymentId(),
                        p.reference(),
                        p.billerReference(),
                        DifferenceType.MISSING_SETTLEMENT_FILE,
                        p.billAmount(),
                        null,
                        DifferenceReviewStatus.PENDING,
                        "Settlement file missing for " + biller.code() + " on " + businessDate,
                        null,
                        null,
                        now))
            .toList();
    List<ReconciliationDifference> savedDiffs = repository.saveDifferences(differences);

    auditLogService.record(
        actor,
        "RECONCILIATION_MISSING_FILE_FLAGGED",
        "SETTLEMENT_FILE",
        file.id(),
        null,
        "MISSING_SETTLEMENT_FILE",
        isPrivileged(actor) ? "Flagged missing settlement file for " + biller.code() : null,
        null);

    return ReconciliationReportView.from(file, biller.code(), biller.name(), savedDiffs);
  }

  private List<PaymentSummary> loadDayPayments(BillerInfo biller, LocalDate businessDate) {
    Instant from = businessDate.atStartOfDay(CAIRO).toInstant();
    Instant to = businessDate.plusDays(1).atStartOfDay(CAIRO).toInstant();
    return paymentPort.findPaymentsByServicesAndWindow(biller.serviceIds(), from, to);
  }

  private List<SettlementLineInput> resolveLines(
      String rawContent, List<SettlementLineInput> structuredLines) {
    if (structuredLines != null && !structuredLines.isEmpty()) {
      return List.copyOf(structuredLines);
    }
    if (rawContent != null && !rawContent.isBlank()) {
      return fileParser.parse(rawContent);
    }
    return List.of();
  }

  private String computeContentHash(
      UUID billerId,
      LocalDate businessDate,
      String rawContent,
      List<SettlementLineInput> lines) {
    if (rawContent != null && !rawContent.isBlank()) {
      return sha256(billerId + "|" + businessDate + "|" + rawContent.trim());
    }
    String canonicalLines =
        lines.stream()
            .map(
                l ->
                    (l.paylinkReference() == null ? "" : l.paylinkReference())
                        + ":"
                        + (l.billerReference() == null ? "" : l.billerReference())
                        + ":"
                        + l.amount().toPlainString()
                        + ":"
                        + l.billerStatus())
            .collect(Collectors.joining("|"));
    return sha256(billerId + "|" + businessDate + "|" + canonicalLines);
  }

  private static ReconciliationDifference toDifferenceEntity(
      UUID fileId, DetectedDifference diff, Instant now) {
    return new ReconciliationDifference(
        UUID.randomUUID(),
        fileId,
        diff.paymentId(),
        diff.paylinkReference(),
        diff.billerReference(),
        diff.differenceType(),
        diff.paylinkAmount(),
        diff.settlementAmount(),
        DifferenceReviewStatus.PENDING,
        diff.note(),
        null,
        null,
        now);
  }

  private BillerInfo resolveBillerOrFallback(UUID billerId) {
    return billerQueryPort
        .findBillerById(billerId)
        .orElse(new BillerInfo(billerId, "UNKNOWN", "Unknown Biller", false, List.of()));
  }

  private static String normalizeActor(String actor) {
    return (actor == null || actor.isBlank() || !actor.contains("|")) ? SYSTEM_ACTOR : actor;
  }

  private static boolean isPrivileged(String actor) {
    return actor.endsWith("|ADMIN") || actor.endsWith("|SUPPORT");
  }

  private static String sha256(String value) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception exception) {
      throw new IllegalStateException("Unable to compute SHA-256 hash", exception);
    }
  }
}
