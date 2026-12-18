package com.paylink.billers.infrastructure.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paylink.billers.domain.model.BillerContracts.BillInquiryRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentResult;
import com.paylink.billers.domain.model.BillerContracts.PaymentOutcome;
import com.paylink.shared.exception.DomainExceptions;
import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link NetCoBatchAdapter} (daily batch CSV biller). */
class NetCoBatchAdapterTest {

  private NetCoBatchAdapter adapter;

  @BeforeEach
  void setUp() {
    adapter = new NetCoBatchAdapter();
  }

  @Test
  void identifiesAsNetcoAndRejectsOnlineInquiry() {
    assertEquals("NETCO", adapter.billerCode());
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> adapter.inquire(new BillInquiryRequest(Map.of("subscriber_id", "123456"))));
  }

  @Test
  void payValidatesSubscriberQueuesBatchCsvAndLeavesOutcomeUnknownPendingReconciliation() {
    BillerPaymentRequest request =
        new BillerPaymentRequest(
            "PL-20261218-000123",
            Money.of(new BigDecimal("200.01")),
            Map.of("subscriber_id", "12345678"));

    BillerPaymentResult result = adapter.pay(request);

    assertEquals(PaymentOutcome.TIMED_OUT, result.outcome());
    String csv = adapter.drainPendingBatchCsv();
    assertTrue(csv.startsWith("paylink_reference,subscriber_id,amount\n"));
    assertTrue(csv.contains("PL-20261218-000123,12345678,200.01"));
    assertEquals("paylink_reference,subscriber_id,amount", adapter.drainPendingBatchCsv());
  }

  @Test
  void payRequiresSubscriberIdAndQueryStatusRemainsUnknownUntilSettlement() {
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            adapter.pay(
                new BillerPaymentRequest(
                    "PL-20261218-000124", Money.of(new BigDecimal("100.00")), Map.of())));

    assertEquals(PaymentOutcome.TIMED_OUT, adapter.queryStatus("PL-20261218-000124").outcome());
  }
}
