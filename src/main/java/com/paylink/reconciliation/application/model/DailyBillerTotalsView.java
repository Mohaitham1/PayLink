package com.paylink.reconciliation.application.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Daily financial totals report separated strictly by biller (FR-28 / US-28).
 *
 * @param businessDate Cairo calendar business date
 * @param billers per-biller totals list
 */
public record DailyBillerTotalsView(LocalDate businessDate, List<BillerDailyTotal> billers) {

  /** Financial and operational metrics for a single biller on {@code businessDate}. */
  public record BillerDailyTotal(
      UUID billerId,
      String billerCode,
      String billerName,
      long completedCount,
      BigDecimal completedBillAmount,
      BigDecimal feesEarned,
      BigDecimal commissionsPaid,
      long failureCount,
      BigDecimal failedAmount) {}
}
