package com.paylink.reconciliation.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paylink.reconciliation.domain.model.SettlementMatchingEngine.ComparisonResult;
import com.paylink.reconciliation.domain.model.SettlementMatchingEngine.PaymentRecord;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link SettlementMatchingEngine}. */
class SettlementMatchingEngineTest {

  private final SettlementMatchingEngine engine = new SettlementMatchingEngine();

  @Test
  void detectsMatchesAmountMismatchStatusMismatchMissingAtBillerAndMissingAtPayLink() {
    UUID p1 = UUID.randomUUID();
    UUID p2 = UUID.randomUUID();
    UUID p3 = UUID.randomUUID();
    UUID p4 = UUID.randomUUID();

    List<PaymentRecord> payments =
        List.of(
            new PaymentRecord(p1, "PL-1", "EC-1", new BigDecimal("350.00"), "Completed"),
            new PaymentRecord(p2, "PL-2", "EC-2", new BigDecimal("120.00"), "Completed"),
            new PaymentRecord(p3, "PL-3", "EC-3", new BigDecimal("50.00"), "Failed"),
            new PaymentRecord(p4, "PL-4", "EC-4", new BigDecimal("75.00"), "Completed"));

    List<SettlementLineInput> lines =
        List.of(
            new SettlementLineInput("PL-1", "EC-1", new BigDecimal("350.00"), "PAID"),
            new SettlementLineInput("PL-2", "EC-2", new BigDecimal("125.00"), "PAID"),
            new SettlementLineInput("PL-3", "EC-3", new BigDecimal("50.00"), "PAID"),
            new SettlementLineInput("PL-999", "EC-999", new BigDecimal("99.00"), "PAID"));

    ComparisonResult result = engine.compare(payments, lines);

    assertEquals(1, result.matchedCount());
    assertTrue(result.unknownResolutions().isEmpty());
    assertEquals(4, result.differences().size());
    assertTrue(
        result.differences().stream()
            .anyMatch(
                d ->
                    p2.equals(d.paymentId())
                        && d.differenceType() == DifferenceType.AMOUNT_MISMATCH));
    assertTrue(
        result.differences().stream()
            .anyMatch(
                d ->
                    p3.equals(d.paymentId())
                        && d.differenceType() == DifferenceType.STATUS_MISMATCH));
    assertTrue(
        result.differences().stream()
            .anyMatch(
                d ->
                    d.paymentId() == null
                        && "PL-999".equals(d.paylinkReference())
                        && d.differenceType() == DifferenceType.MISSING_AT_PAYLINK));
    assertTrue(
        result.differences().stream()
            .anyMatch(
                d ->
                    p4.equals(d.paymentId())
                        && d.differenceType() == DifferenceType.MISSING_AT_BILLER));
  }

  @Test
  void resolvesUnknownPaymentsAsPaidWhenInFileOrFailedWhenAbsentFromFile() {
    UUID unknownPaidId = UUID.randomUUID();
    UUID unknownAbsentId = UUID.randomUUID();

    List<PaymentRecord> payments =
        List.of(
            new PaymentRecord(
                unknownPaidId, "PL-U1", null, new BigDecimal("100.00"), "Unknown"),
            new PaymentRecord(
                unknownAbsentId, "PL-U2", null, new BigDecimal("200.00"), "Unknown"));

    List<SettlementLineInput> lines =
        List.of(new SettlementLineInput("PL-U1", "EC-U1", new BigDecimal("100.00"), "PAID"));

    ComparisonResult result = engine.compare(payments, lines);

    assertEquals(1, result.matchedCount());
    assertTrue(result.differences().isEmpty());
    assertEquals(2, result.unknownResolutions().size());
    assertTrue(
        result.unknownResolutions().stream()
            .anyMatch(r -> r.paymentId().equals(unknownPaidId) && r.paid()));
    assertTrue(
        result.unknownResolutions().stream()
            .anyMatch(r -> r.paymentId().equals(unknownAbsentId) && !r.paid()));
  }
}
