package com.paylink.billers.infrastructure.adapter;

import com.paylink.billers.domain.model.BillerContracts.BillerPaymentRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentResult;
import com.paylink.billers.domain.port.BillerAdapter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.springframework.stereotype.Component;

/**
 * Adapter for NetCo (internet): daily batch CSV integration.
 *
 * <p>NetCo does not expose a real-time payment or inquiry HTTP API. Submitting a payment validates
 * {@code subscriber_id}, queues the batch item for daily CSV export, and returns {@link
 * BillerPaymentResult#timedOut()} so PayLink retains the payment in {@code Unknown} status with the
 * wallet hold active until the daily settlement CSV resolves it during Reconciliation.
 */
@Component
public class NetCoBatchAdapter implements BillerAdapter {

  private static final String BATCH_HEADER = "paylink_reference,subscriber_id,amount";

  private final Queue<BatchEntry> pendingBatch = new ConcurrentLinkedQueue<>();

  @Override
  public String billerCode() {
    return "NETCO";
  }

  @Override
  public BillerPaymentResult pay(BillerPaymentRequest request) {
    String subscriberId = requireInput(request.inputValues(), "subscriber_id");
    BigDecimal normalizedAmount =
        request.amount().amount().setScale(2, RoundingMode.HALF_UP);
    pendingBatch.add(new BatchEntry(request.reference(), subscriberId.trim(), normalizedAmount));
    return BillerPaymentResult.timedOut();
  }

  @Override
  public BillerPaymentResult queryStatus(String reference) {
    return BillerPaymentResult.timedOut();
  }

  /** Drains currently queued batch entries and formats the daily NetCo batch CSV payload. */
  public String drainPendingBatchCsv() {
    List<BatchEntry> drained = new ArrayList<>();
    BatchEntry entry;
    while ((entry = pendingBatch.poll()) != null) {
      drained.add(entry);
    }
    return formatBatchCsv(drained);
  }

  /** Formats batch entries as {@code paylink_reference,subscriber_id,amount}. */
  public String formatBatchCsv(List<BatchEntry> entries) {
    StringBuilder builder = new StringBuilder(BATCH_HEADER);
    for (BatchEntry entry : entries) {
      builder
          .append('\n')
          .append(entry.paylinkReference())
          .append(',')
          .append(entry.subscriberId())
          .append(',')
          .append(entry.amount().setScale(2, RoundingMode.HALF_UP).toPlainString());
    }
    return builder.toString();
  }

  /** Single outbound daily batch record for NetCo. */
  public record BatchEntry(String paylinkReference, String subscriberId, BigDecimal amount) {}
}
