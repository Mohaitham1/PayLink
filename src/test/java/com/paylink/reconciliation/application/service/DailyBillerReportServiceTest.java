package com.paylink.reconciliation.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.paylink.fees.application.port.CommissionQueryPort;
import com.paylink.payments.application.port.ReconciliationPaymentPort;
import com.paylink.payments.application.port.ReconciliationPaymentPort.PaymentSummary;
import com.paylink.reconciliation.application.model.DailyBillerTotalsView;
import com.paylink.reconciliation.application.port.BillerQueryPort;
import com.paylink.reconciliation.application.port.BillerQueryPort.BillerInfo;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for {@link DailyBillerReportService} (FR-28 / US-28). */
@ExtendWith(MockitoExtension.class)
class DailyBillerReportServiceTest {

  @Mock private BillerQueryPort billerQueryPort;
  @Mock private ReconciliationPaymentPort paymentPort;
  @Mock private CommissionQueryPort commissionQueryPort;

  @InjectMocks private DailyBillerReportService reportService;

  @Test
  void computesSeparateDailyTotalsPerBiller() {
    UUID electroId = UUID.randomUUID();
    UUID electroService = UUID.randomUUID();
    UUID aquaId = UUID.randomUUID();
    UUID aquaService = UUID.randomUUID();
    UUID completedPaymentId = UUID.randomUUID();

    when(billerQueryPort.listAllBillers())
        .thenReturn(
            List.of(
                new BillerInfo(electroId, "ELECTROCO", "ElectroCo", true, List.of(electroService)),
                new BillerInfo(aquaId, "AQUACO", "AquaCo", true, List.of(aquaService))));

    when(paymentPort.findPaymentsByServicesAndWindow(eq(List.of(electroService)), any(), any()))
        .thenReturn(
            List.of(
                new PaymentSummary(
                    completedPaymentId,
                    electroService,
                    "PL-1",
                    "EC-1",
                    new BigDecimal("350.00"),
                    new BigDecimal("2.50"),
                    new BigDecimal("352.50"),
                    "Completed",
                    Instant.now()),
                new PaymentSummary(
                    UUID.randomUUID(),
                    electroService,
                    "PL-2",
                    null,
                    new BigDecimal("100.00"),
                    new BigDecimal("2.50"),
                    new BigDecimal("102.50"),
                    "Refunded",
                    Instant.now())));

    when(paymentPort.findPaymentsByServicesAndWindow(eq(List.of(aquaService)), any(), any()))
        .thenReturn(List.of());

    when(commissionQueryPort.sumCreditedCommissionsForPayments(List.of(completedPaymentId)))
        .thenReturn(new BigDecimal("1.00"));
    when(commissionQueryPort.sumCreditedCommissionsForPayments(List.of()))
        .thenReturn(BigDecimal.ZERO);

    DailyBillerTotalsView totals = reportService.getDailyTotals(LocalDate.of(2026, 12, 18));

    assertEquals(2, totals.billers().size());
    var electro = totals.billers().get(0);
    assertEquals("ELECTROCO", electro.billerCode());
    assertEquals(1, electro.completedCount());
    assertEquals(new BigDecimal("350.00"), electro.completedBillAmount());
    assertEquals(new BigDecimal("2.50"), electro.feesEarned());
    assertEquals(new BigDecimal("1.00"), electro.commissionsPaid());
    assertEquals(1, electro.failureCount());
    assertEquals(new BigDecimal("100.00"), electro.failedAmount());

    var aqua = totals.billers().get(1);
    assertEquals("AQUACO", aqua.billerCode());
    assertEquals(0, aqua.completedCount());
    assertEquals(new BigDecimal("0.00"), aqua.completedBillAmount());
  }
}
