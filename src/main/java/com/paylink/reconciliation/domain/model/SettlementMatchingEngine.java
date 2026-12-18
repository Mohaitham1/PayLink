package com.paylink.reconciliation.domain.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Pure domain comparison engine implementing PayLink reconciliation rules (US-26, AMB-27, Hard Case
 * 7).
 *
 * <ul>
 *   <li>Only {@code Unknown} payments are automatically resolved (to {@code Completed} if confirmed
 *       paid in settlement with matching amount, or {@code Failed -> Refunded} if failed/absent).
 *   <li>All other discrepancies (amount mismatches, status mismatches such as PayLink {@code
 *       Failed} vs settlement {@code PAID}, missing at PayLink, missing at biller) are flagged for
 *       Support review without altering payment states or balances.
 * </ul>
 */
public class SettlementMatchingEngine {

  /** Compares PayLink payment records against parsed settlement lines for one biller/day. */
  public ComparisonResult compare(
      List<PaymentRecord> payments, List<SettlementLineInput> settlementLines) {
    Objects.requireNonNull(payments, "payments must not be null");
    Objects.requireNonNull(settlementLines, "settlementLines must not be null");

    Map<String, PaymentRecord> byPaylinkRef = new LinkedHashMap<>();
    Map<String, PaymentRecord> byBillerRef = new LinkedHashMap<>();
    for (PaymentRecord payment : payments) {
      if (payment.reference() != null) {
        byPaylinkRef.put(payment.reference(), payment);
      }
      if (payment.billerReference() != null) {
        byBillerRef.put(payment.billerReference(), payment);
      }
    }

    int matchedCount = 0;
    List<DetectedDifference> differences = new ArrayList<>();
    List<UnknownResolution> unknownResolutions = new ArrayList<>();
    Set<UUID> seenPaymentIds = new LinkedHashSet<>();

    for (SettlementLineInput line : settlementLines) {
      PaymentRecord match = findMatch(line, byPaylinkRef, byBillerRef);
      if (match == null) {
        differences.add(
            new DetectedDifference(
                null,
                line.paylinkReference(),
                line.billerReference(),
                DifferenceType.MISSING_AT_PAYLINK,
                null,
                line.amount(),
                "Settlement record not found in PayLink for this business date"));
        continue;
      }

      if (!seenPaymentIds.add(match.paymentId())) {
        differences.add(
            new DetectedDifference(
                match.paymentId(),
                match.reference(),
                line.billerReference(),
                DifferenceType.STATUS_MISMATCH,
                match.billAmount(),
                line.amount(),
                "Duplicate settlement line for payment " + match.reference()));
        continue;
      }

      String status = match.status();
      if ("Unknown".equalsIgnoreCase(status)) {
        if (line.isPaid()) {
          if (line.amount().compareTo(match.billAmount()) != 0) {
            differences.add(
                new DetectedDifference(
                    match.paymentId(),
                    match.reference(),
                    line.billerReference(),
                    DifferenceType.AMOUNT_MISMATCH,
                    match.billAmount(),
                    line.amount(),
                    "Unknown payment amount differs from settlement amount; manual review "
                        + "required"));
          } else {
            unknownResolutions.add(
                new UnknownResolution(match.paymentId(), true, null));
            matchedCount++;
          }
        } else if (line.isFailed()) {
          unknownResolutions.add(
              new UnknownResolution(match.paymentId(), false, "SETTLEMENT_FAILED"));
          matchedCount++;
        } else {
          differences.add(
              new DetectedDifference(
                  match.paymentId(),
                  match.reference(),
                  line.billerReference(),
                  DifferenceType.STATUS_MISMATCH,
                  match.billAmount(),
                  line.amount(),
                  "Unsupported settlement status '" + line.billerStatus()
                      + "' for Unknown payment"));
        }
      } else if ("Completed".equalsIgnoreCase(status)) {
        if (line.isFailed() || !line.isPaid()) {
          differences.add(
              new DetectedDifference(
                  match.paymentId(),
                  match.reference(),
                  line.billerReference(),
                  DifferenceType.STATUS_MISMATCH,
                  match.billAmount(),
                  line.amount(),
                  "PayLink status is Completed but settlement reports " + line.billerStatus()));
        } else if (line.amount().compareTo(match.billAmount()) != 0) {
          differences.add(
              new DetectedDifference(
                  match.paymentId(),
                  match.reference(),
                  line.billerReference(),
                  DifferenceType.AMOUNT_MISMATCH,
                  match.billAmount(),
                  line.amount(),
                  "Completed payment bill amount differs from settlement amount"));
        } else {
          matchedCount++;
        }
      } else {
        // Failed, Refunded, Rejected, SentToBiller, etc.
        if (line.isPaid()) {
          differences.add(
              new DetectedDifference(
                  match.paymentId(),
                  match.reference(),
                  line.billerReference(),
                  DifferenceType.STATUS_MISMATCH,
                  match.billAmount(),
                  line.amount(),
                  "PayLink status is " + status + " but settlement reports "
                      + line.billerStatus()));
        } else {
          matchedCount++;
        }
      }
    }

    for (PaymentRecord payment : payments) {
      if (seenPaymentIds.contains(payment.paymentId())) {
        continue;
      }
      if ("Unknown".equalsIgnoreCase(payment.status())) {
        unknownResolutions.add(
            new UnknownResolution(payment.paymentId(), false, "MISSING_IN_SETTLEMENT"));
      } else if ("Completed".equalsIgnoreCase(payment.status())) {
        differences.add(
            new DetectedDifference(
                payment.paymentId(),
                payment.reference(),
                payment.billerReference(),
                DifferenceType.MISSING_AT_BILLER,
                payment.billAmount(),
                null,
                "Completed PayLink payment is absent from biller settlement file"));
      }
    }

    return new ComparisonResult(
        matchedCount, List.copyOf(differences), List.copyOf(unknownResolutions));
  }

  private static PaymentRecord findMatch(
      SettlementLineInput line,
      Map<String, PaymentRecord> byPaylinkRef,
      Map<String, PaymentRecord> byBillerRef) {
    if (line.paylinkReference() != null) {
      PaymentRecord byRef = byPaylinkRef.get(line.paylinkReference());
      if (byRef != null) {
        return byRef;
      }
    }
    if (line.billerReference() != null) {
      return byBillerRef.get(line.billerReference());
    }
    return null;
  }

  /** Immutable payment snapshot needed for reconciliation matching. */
  public record PaymentRecord(
      UUID paymentId,
      String reference,
      String billerReference,
      BigDecimal billAmount,
      String status) {}

  /** Discrepancy identified during comparison. */
  public record DetectedDifference(
      UUID paymentId,
      String paylinkReference,
      String billerReference,
      DifferenceType differenceType,
      BigDecimal paylinkAmount,
      BigDecimal settlementAmount,
      String note) {}

  /** Resolution action to apply to an {@code Unknown} payment. */
  public record UnknownResolution(UUID paymentId, boolean paid, String reasonCode) {}

  /** Complete result of comparing PayLink payments with settlement lines. */
  public record ComparisonResult(
      int matchedCount,
      List<DetectedDifference> differences,
      List<UnknownResolution> unknownResolutions) {}
}
