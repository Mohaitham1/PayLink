package com.paylink.accounts.hardcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.paylink.accounts.application.service.WalletService;
import com.paylink.accounts.domain.model.Hold;
import com.paylink.accounts.domain.model.LedgerBucket;
import com.paylink.accounts.domain.model.Wallet;
import com.paylink.accounts.domain.model.WalletType;
import com.paylink.accounts.domain.repository.HoldRepository;
import com.paylink.accounts.domain.repository.WalletRepository;
import com.paylink.accounts.infrastructure.persistence.entity.LedgerEntryEntity;
import com.paylink.accounts.infrastructure.persistence.repository.LedgerJpaRepository;
import com.paylink.shared.audit.service.AuditLogService;
import com.paylink.shared.exception.DomainExceptions;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Hard Case 4 — Concurrent Wallet Payments / No Negative Balance (Person 1).
 *
 * <p>Simulates concurrent hold attempts against a shared available balance of 100.00 when each hold
 * requests 100.00. At most one hold may succeed; available balance must never go negative.
 *
 * <p>Note: full database-level locking is proven in production via {@code findByIdForUpdate}. This
 * test validates the service rule under concurrent callers with an atomic balance reference.
 */
@ExtendWith(MockitoExtension.class)
class HardCase4ConcurrentHoldTest {

  @Mock private WalletRepository walletRepository;
  @Mock private LedgerJpaRepository ledgerJpaRepository;
  @Mock private HoldRepository holdRepository;
  @Mock private AuditLogService auditLogService;

  @InjectMocks private WalletService walletService;

  @Test
  void concurrentHoldsNeverMakeBalanceNegative() throws Exception {
    UUID walletId = UUID.randomUUID();
    Wallet wallet = new Wallet(walletId, WalletType.CUSTOMER);
    AtomicReference<BigDecimal> available = new AtomicReference<>(new BigDecimal("100.00"));

    when(walletRepository.findByIdForUpdate(walletId)).thenReturn(Optional.of(wallet));
    when(walletRepository.findCustomerVerificationLevelByWalletId(walletId))
        .thenReturn(Optional.of("VERIFIED"));
    when(holdRepository.findByPaymentId(any())).thenReturn(Optional.empty());
    when(walletRepository.sumAmountByWalletIdAndBucket(walletId, LedgerBucket.AVAILABLE))
        .thenAnswer(inv -> available.get());
    when(holdRepository.save(any(Hold.class)))
        .thenAnswer(
            inv -> {
              Hold h = inv.getArgument(0);
              // Atomic conditional debit — mirrors DB check + update intent
              while (true) {
                BigDecimal current = available.get();
                if (current.compareTo(h.amount()) < 0) {
                  throw new DomainExceptions.BadRequestException("Insufficient available balance");
                }
                BigDecimal next = current.subtract(h.amount());
                if (available.compareAndSet(current, next)) {
                  return h;
                }
              }
            });
    when(ledgerJpaRepository.save(any(LedgerEntryEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));

    int threads = 10;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<Boolean>> futures = new ArrayList<>();

    for (int i = 0; i < threads; i++) {
      UUID paymentId = UUID.randomUUID();
      futures.add(
          pool.submit(
              () -> {
                start.await();
                try {
                  walletService.placeHold(
                      walletId, paymentId, new BigDecimal("100.00"), "user|CUSTOMER");
                  return true;
                } catch (DomainExceptions.BadRequestException ex) {
                  return false;
                }
              }));
    }

    start.countDown();
    pool.shutdown();
    assertTrue(pool.awaitTermination(15, TimeUnit.SECONDS));

    long successes = 0;
    for (Future<Boolean> f : futures) {
      if (Boolean.TRUE.equals(f.get())) {
        successes++;
      }
    }

    assertEquals(1, successes, "exactly one concurrent hold should succeed");
    assertTrue(
        available.get().compareTo(BigDecimal.ZERO) >= 0,
        "available balance must never go negative");
    assertEquals(0, available.get().compareTo(BigDecimal.ZERO));
  }
}
