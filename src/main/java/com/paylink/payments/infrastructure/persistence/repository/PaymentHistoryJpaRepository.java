package com.paylink.payments.infrastructure.persistence.repository;

import com.paylink.payments.infrastructure.persistence.entity.PaymentHistoryEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Defines PaymentHistoryJpaRepository for the PayLink module.
 */
public interface PaymentHistoryJpaRepository extends JpaRepository<PaymentHistoryEntity, UUID> {
  List<PaymentHistoryEntity> findByPaymentIdOrderByOccurredAtAsc(UUID paymentId);
}
