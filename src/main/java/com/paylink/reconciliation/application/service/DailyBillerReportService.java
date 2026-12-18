package com.paylink.reconciliation.application.service;

import com.paylink.fees.application.port.CommissionQueryPort;
import com.paylink.payments.application.port.ReconciliationPaymentPort;
import com.paylink.payments.application.port.ReconciliationPaymentPort.PaymentSummary;
import com.paylink.reconciliation.application.model.DailyBillerTotalsView;
import com.paylink.reconciliation.application.model.DailyBillerTotalsView.BillerDailyTotal;
import com.paylink.reconciliation.application.port.BillerQueryPort;
import com.paylink.reconciliation.application.port.BillerQueryPort.BillerInfo;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service producing daily per-biller totals (payment volume, fees earned, commissions
 * paid, and failures) strictly separated per biller (FR-28 / US-28).
 */
@Service
@Transactional(readOnly = true)
public class DailyBillerReportService {

  private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

  private final BillerQueryPort billerQueryPort;
  private final ReconciliationPaymentPort paymentPort;
  private final CommissionQueryPort commissionQueryPort;

  /** Creates the report service. */
  public DailyBillerReportService(
      BillerQueryPort billerQueryPort,
      ReconciliationPaymentPort paymentPort,
      CommissionQueryPort commissionQueryPort) {
    this.billerQueryPort =
        Objects.requireNonNull(billerQueryPort, "billerQueryPort must not be null");
    this.paymentPort = Objects.requireNonNull(paymentPort, "paymentPort must not be null");
    this.commissionQueryPort =
        Objects.requireNonNull(commissionQueryPort, "commissionQueryPort must not be null");
  }

  /** Computes daily totals for each biller on {@code businessDate} (Africa/Cairo). */
  public DailyBillerTotalsView getDailyTotals(LocalDate businessDate) {
    Objects.requireNonNull(businessDate, "businessDate must not be null");
    Instant from = businessDate.atStartOfDay(CAIRO).toInstant();
    Instant to = businessDate.plusDays(1).atStartOfDay(CAIRO).toInstant();

    List<BillerDailyTotal> billerTotals =
        billerQueryPort.listAllBillers().stream()
            .map(biller -> computeForBiller(biller, from, to))
            .toList();

    return new DailyBillerTotalsView(businessDate, billerTotals);
  }

  private BillerDailyTotal computeForBiller(BillerInfo biller, Instant from, Instant to) {
    List<PaymentSummary> payments =
        paymentPort.findPaymentsByServicesAndWindow(biller.serviceIds(), from, to);

    List<PaymentSummary> completed =
        payments.stream().filter(p -> "Completed".equalsIgnoreCase(p.status())).toList();

    List<PaymentSummary> failed =
        payments.stream().filter(p -> isFailureStatus(p.status())).toList();

    BigDecimal completedBillAmount =
        completed.stream()
            .map(PaymentSummary::billAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

    BigDecimal feesEarned =
        completed.stream()
            .map(PaymentSummary::feeAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

    List<UUID> completedIds = completed.stream().map(PaymentSummary::paymentId).toList();
    BigDecimal commissionsPaid =
        commissionQueryPort
            .sumCreditedCommissionsForPayments(completedIds)
            .setScale(2, RoundingMode.HALF_UP);

    BigDecimal failedAmount =
        failed.stream()
            .map(PaymentSummary::billAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

    return new BillerDailyTotal(
        biller.id(),
        biller.code(),
        biller.name(),
        completed.size(),
        completedBillAmount,
        feesEarned,
        commissionsPaid,
        failed.size(),
        failedAmount);
  }

  private static boolean isFailureStatus(String status) {
    return "Failed".equalsIgnoreCase(status)
        || "Refunded".equalsIgnoreCase(status)
        || "Rejected".equalsIgnoreCase(status);
  }
}
