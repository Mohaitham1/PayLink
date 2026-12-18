package com.paylink.reconciliation.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Objects;

/**
 * Normalized settlement line parsed from a biller's daily settlement file.
 *
 * @param paylinkReference PayLink payment reference (preferred matching key)
 * @param billerReference external biller reference (secondary matching key)
 * @param amount biller-reported payment amount
 * @param billerStatus normalized biller status (defaults to {@code PAID} when omitted)
 */
public record SettlementLineInput(
    String paylinkReference,
    String billerReference,
    BigDecimal amount,
    String billerStatus) {

  /** Validates and normalizes settlement line fields. */
  public SettlementLineInput {
    paylinkReference = normalizeOptional(paylinkReference);
    billerReference = normalizeOptional(billerReference);
    if (paylinkReference == null && billerReference == null) {
      throw new IllegalArgumentException(
          "Either paylinkReference or billerReference must be provided");
    }
    Objects.requireNonNull(amount, "amount must not be null");
    if (amount.signum() < 0) {
      throw new IllegalArgumentException("amount must not be negative");
    }
    amount = amount.setScale(2, RoundingMode.HALF_UP);
    billerStatus =
        (billerStatus == null || billerStatus.isBlank())
            ? "PAID"
            : billerStatus.trim().toUpperCase(Locale.ROOT);
  }

  /** Returns true if the settlement line indicates the biller settled the payment as paid. */
  public boolean isPaid() {
    return "PAID".equals(billerStatus)
        || "COMPLETED".equals(billerStatus)
        || "SUCCESS".equals(billerStatus)
        || "CONFIRMED".equals(billerStatus);
  }

  /** Returns true if the settlement line explicitly marks the payment as failed or refused. */
  public boolean isFailed() {
    return "FAILED".equals(billerStatus)
        || "DECLINED".equals(billerStatus)
        || "REFUSED".equals(billerStatus);
  }

  private static String normalizeOptional(String value) {
    return (value == null || value.isBlank()) ? null : value.trim();
  }
}
