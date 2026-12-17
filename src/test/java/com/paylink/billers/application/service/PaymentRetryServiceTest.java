package com.paylink.billers.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.billers.infrastructure.persistence.entity.PaymentRetryEntity;
import com.paylink.billers.infrastructure.persistence.repository.PaymentRetryJpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for the re-query schedule (1, 5 and 15 minutes). */
@ExtendWith(MockitoExtension.class)
class PaymentRetryServiceTest {

  @Mock private PaymentRetryJpaRepository repository;

  private PaymentRetryService service;

  @BeforeEach
  void setUp() {
    service = new PaymentRetryService(repository, new long[] {1, 5, 15});
  }

  @Test
  void schedulesThreeRequeriesAfterOneFiveAndFifteenMinutes() {
    UUID paymentId = UUID.randomUUID();
    Instant start = Instant.parse("2026-12-16T10:00:11Z");
    when(repository.existsByPaymentId(paymentId)).thenReturn(false);

    service.scheduleRequeries(paymentId, start);

    ArgumentCaptor<PaymentRetryEntity> captor = ArgumentCaptor.forClass(PaymentRetryEntity.class);
    verify(repository, times(3)).save(captor.capture());
    List<PaymentRetryEntity> saved = captor.getAllValues();
    assertEquals(Instant.parse("2026-12-16T10:01:11Z"), saved.get(0).getScheduledAt());
    assertEquals(Instant.parse("2026-12-16T10:05:11Z"), saved.get(1).getScheduledAt());
    assertEquals(Instant.parse("2026-12-16T10:15:11Z"), saved.get(2).getScheduledAt());
    assertEquals(3, saved.get(2).getAttemptNumber());
  }

  @Test
  void schedulingTwiceDoesNothingTheSecondTime() {
    UUID paymentId = UUID.randomUUID();
    when(repository.existsByPaymentId(paymentId)).thenReturn(true);

    service.scheduleRequeries(paymentId, Instant.now());

    verify(repository, never()).save(any());
  }

  @Test
  void dueRetriesAreReturnedAsTasks() {
    Instant now = Instant.parse("2026-12-16T10:02:00Z");
    UUID paymentId = UUID.randomUUID();
    PaymentRetryEntity retry =
        new PaymentRetryEntity(
            UUID.randomUUID(), paymentId, 1, Instant.parse("2026-12-16T10:01:11Z"), "PENDING");
    when(repository.findByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc("PENDING", now))
        .thenReturn(List.of(retry));

    List<PaymentRetryService.RetryTask> tasks = service.findDueRetries(now);

    assertEquals(1, tasks.size());
    assertEquals(paymentId, tasks.get(0).paymentId());
  }
}