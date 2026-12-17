package com.paylink.billers.infrastructure.persistence.repository;

import com.paylink.billers.infrastructure.persistence.entity.PaymentRetryEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for payment re-query retries. */
public interface PaymentRetryJpaRepository extends JpaRepository<PaymentRetryEntity, UUID> {

  boolean existsByPaymentId(UUID paymentId);

  List<PaymentRetryEntity> findByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
      String status, Instant now);

  List<PaymentRetryEntity> findByPaymentIdAndStatus(UUID paymentId, String status);
}