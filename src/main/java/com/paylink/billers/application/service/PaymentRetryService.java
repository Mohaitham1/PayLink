package com.paylink.billers.application.service;

import com.paylink.billers.infrastructure.persistence.entity.PaymentRetryEntity;
import com.paylink.billers.infrastructure.persistence.repository.PaymentRetryJpaRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps the stored re-query schedule of Unknown payments (1, 5 and 15 minutes, from config). The
 * rows survive a restart. Payment Processing runs the due tasks through the biller adapter and
 * applies the result to the payment.
 */
@Service
public class PaymentRetryService {

  private static final String PENDING = "PENDING";

  /** A re-query that is due. */
  public record RetryTask(UUID retryId, UUID paymentId, int attemptNumber) {}

  private final PaymentRetryJpaRepository repository;
  private final long[] delaysMinutes;

  /** Creates the service. The delays come from configuration. */
  public PaymentRetryService(
      PaymentRetryJpaRepository repository,
      @Value("${paylink.billers.retry-delays-minutes}") long[] delaysMinutes) {
    this.repository = repository;
    this.delaysMinutes = delaysMinutes;
  }

  /**
   * Schedules the re-queries of a payment that just became Unknown. Calling it twice is safe.
   *
   * @param paymentId the payment identifier
   * @param unknownSince the moment the payment became Unknown
   */
  @Transactional
  public void scheduleRequeries(UUID paymentId, Instant unknownSince) {
    if (repository.existsByPaymentId(paymentId)) {
      return;
    }
    for (int index = 0; index < delaysMinutes.length; index++) {
      repository.save(
          new PaymentRetryEntity(
              UUID.randomUUID(),
              paymentId,
              index + 1,
              unknownSince.plus(Duration.ofMinutes(delaysMinutes[index])),
              PENDING));
    }
  }

  /**
   * Returns the re-queries that are due now, oldest first.
   *
   * @param now the current time
   * @return the due tasks
   */
  @Transactional(readOnly = true)
  public List<RetryTask> findDueRetries(Instant now) {
    return repository
        .findByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(PENDING, now)
        .stream()
        .map(
            retry ->
                new RetryTask(retry.getId(), retry.getPaymentId(), retry.getAttemptNumber()))
        .toList();
  }

  /**
   * Marks a re-query as done. Every attempt counts, whatever the biller answered (AMB-39).
   *
   * @param retryId the retry identifier
   * @param answered true if the biller gave a clear answer, false if it did not
   * @param now the current time
   */
  @Transactional
  public void markExecuted(UUID retryId, boolean answered, Instant now) {
    repository
        .findById(retryId)
        .ifPresent(retry -> retry.finish(answered ? "COMPLETED" : "FAILED", now));
  }

  /**
   * Cancels the remaining re-queries once the payment is resolved.
   *
   * @param paymentId the payment identifier
   * @param now the current time
   */
  @Transactional
  public void cancelPending(UUID paymentId, Instant now) {
    repository
        .findByPaymentIdAndStatus(paymentId, PENDING)
        .forEach(retry -> retry.finish("CANCELLED", now));
  }
}