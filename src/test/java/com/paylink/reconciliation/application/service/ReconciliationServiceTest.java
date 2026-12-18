package com.paylink.reconciliation.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.payments.application.port.ReconciliationPaymentPort;
import com.paylink.payments.application.port.ReconciliationPaymentPort.PaymentSummary;
import com.paylink.reconciliation.application.model.ReconciliationReportView;
import com.paylink.reconciliation.application.port.BillerQueryPort;
import com.paylink.reconciliation.application.port.BillerQueryPort.BillerInfo;
import com.paylink.reconciliation.application.port.ReconciliationRepository;
import com.paylink.reconciliation.domain.model.DifferenceReviewStatus;
import com.paylink.reconciliation.domain.model.DifferenceType;
import com.paylink.reconciliation.domain.model.ReconciliationDifference;
import com.paylink.reconciliation.domain.model.SettlementFile;
import com.paylink.reconciliation.domain.model.SettlementFileStatus;
import com.paylink.reconciliation.domain.model.SettlementMatchingEngine;
import com.paylink.reconciliation.infrastructure.adapter.CsvSettlementFileParser;
import com.paylink.shared.audit.service.AuditLogService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for {@link ReconciliationService}. */
@ExtendWith(MockitoExtension.class)
class ReconciliationServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-18T02:00:00Z");
  private static final LocalDate DAY = LocalDate.of(2026, 12, 17);

  @Mock private ReconciliationRepository repository;
  @Mock private BillerQueryPort billerQueryPort;
  @Mock private ReconciliationPaymentPort paymentPort;
  @Mock private AuditLogService auditLogService;

  private ReconciliationService service;

  @BeforeEach
  void setUp() {
    service =
        new ReconciliationService(
            repository,
            billerQueryPort,
            paymentPort,
            new CsvSettlementFileParser(),
            auditLogService,
            new SettlementMatchingEngine(),
            Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void reconcilesSettlementCsvResolvesUnknownAndFlagsHardCase7Mismatch() {
    UUID billerId = UUID.randomUUID();
    UUID serviceId = UUID.randomUUID();
    UUID unknownPaidId = UUID.randomUUID();
    UUID failedPaylinkId = UUID.randomUUID();

    when(billerQueryPort.findBillerById(billerId))
        .thenReturn(
            Optional.of(
                new BillerInfo(
                    billerId, "ELECTROCO", "ElectroCo", true, List.of(serviceId))));
    when(repository.findFileByBillerAndDateAndHash(eq(billerId), eq(DAY), any()))
        .thenReturn(Optional.empty());
    when(repository.saveFile(any(SettlementFile.class))).thenAnswer(inv -> inv.getArgument(0));
    when(paymentPort.findPaymentsByServicesAndWindow(eq(List.of(serviceId)), any(), any()))
        .thenReturn(
            List.of(
                new PaymentSummary(
                    unknownPaidId,
                    serviceId,
                    "PL-20261217-100001",
                    null,
                    new BigDecimal("350.00"),
                    new BigDecimal("2.50"),
                    new BigDecimal("352.50"),
                    "Unknown",
                    NOW),
                new PaymentSummary(
                    failedPaylinkId,
                    serviceId,
                    "PL-20261217-100002",
                    null,
                    new BigDecimal("50.00"),
                    new BigDecimal("2.50"),
                    new BigDecimal("52.50"),
                    "Failed",
                    NOW)));
    when(repository.saveDifferences(any())).thenAnswer(inv -> inv.getArgument(0));

    String csv =
        "paylink_reference,biller_reference,amount,status\n"
            + "PL-20261217-100001,EC-100001,350.00,PAID\n"
            + "PL-20261217-100002,EC-100002,50.00,PAID\n";

    ReconciliationReportView report =
        service.reconcileSettlementFile(
            billerId, DAY, "electroco-20261217.csv", csv, null, "support-1|SUPPORT");

    assertEquals(SettlementFileStatus.COMPLETED, report.status());
    assertEquals(2, report.totalLines());
    assertEquals(1, report.matchedCount());
    assertEquals(1, report.differenceCount());
    assertEquals(DifferenceType.STATUS_MISMATCH, report.differences().getFirst().differenceType());

    verify(paymentPort)
        .resolveUnknownPayment(unknownPaidId, true, null, "SYSTEM|RECONCILIATION");
    verify(paymentPort, never())
        .resolveUnknownPayment(eq(failedPaylinkId), eq(true), any(), any());
    verify(auditLogService)
        .record(
            eq("support-1|SUPPORT"),
            eq("RECONCILIATION_COMPLETED"),
            eq("SETTLEMENT_FILE"),
            any(),
            eq(null),
            eq("RECONCILIATION_RUN"),
            any(),
            eq(null));
  }

  @Test
  void returnsExistingReportIdempotentlyWhenIdenticalFileIsResubmitted() {
    UUID billerId = UUID.randomUUID();
    UUID fileId = UUID.randomUUID();
    SettlementFile completedFile =
        new SettlementFile(
            fileId,
            billerId,
            DAY,
            "electroco.csv",
            "hash",
            SettlementFileStatus.COMPLETED,
            1,
            1,
            0,
            NOW,
            NOW);

    when(billerQueryPort.findBillerById(billerId))
        .thenReturn(
            Optional.of(
                new BillerInfo(
                    billerId,
                    "ELECTROCO",
                    "ElectroCo",
                    true,
                    List.of(UUID.randomUUID()))));
    when(repository.findFileByBillerAndDateAndHash(eq(billerId), eq(DAY), any()))
        .thenReturn(Optional.of(completedFile));
    when(repository.findDifferencesByFileId(fileId, null)).thenReturn(List.of());

    ReconciliationReportView report =
        service.reconcileSettlementFile(
            billerId,
            DAY,
            "electroco.csv",
            "PL-1,EC-1,50.00,PAID",
            null,
            "support-1|SUPPORT");

    assertEquals(fileId, report.settlementFileId());
    verify(paymentPort, never()).findPaymentsByServicesAndWindow(any(), any(), any());
    verify(repository, never()).saveFile(any());
  }

  @Test
  void reviewDifferenceUpdatesStatusAndWritesAuditEntry() {
    UUID diffId = UUID.randomUUID();
    UUID fileId = UUID.randomUUID();
    ReconciliationDifference existing =
        new ReconciliationDifference(
            diffId,
            fileId,
            UUID.randomUUID(),
            "PL-1",
            "EC-1",
            DifferenceType.STATUS_MISMATCH,
            new BigDecimal("50.00"),
            new BigDecimal("50.00"),
            DifferenceReviewStatus.PENDING,
            "Mismatch",
            null,
            null,
            NOW);

    when(repository.findDifferenceById(diffId)).thenReturn(Optional.of(existing));
    when(repository.saveDifference(any())).thenAnswer(inv -> inv.getArgument(0));

    var updated =
        service.reviewDifference(
            diffId,
            DifferenceReviewStatus.RESOLVED,
            "Confirmed with biller support",
            "sup-1|SUPPORT");

    assertEquals(DifferenceReviewStatus.RESOLVED, updated.reviewStatus());
    assertEquals("sup-1|SUPPORT", updated.reviewedBy());
    verify(auditLogService)
        .record(
            eq("sup-1|SUPPORT"),
            eq("RECONCILIATION_DIFFERENCE_REVIEWED"),
            eq("RECONCILIATION_DIFFERENCE"),
            eq(diffId),
            eq(new BigDecimal("50.00")),
            eq("RECONCILIATION_REVIEW"),
            eq("Confirmed with biller support"),
            eq(null));
  }
}
