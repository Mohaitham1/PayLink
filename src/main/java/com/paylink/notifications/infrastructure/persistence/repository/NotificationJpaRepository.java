package com.paylink.notifications.infrastructure.persistence.repository;

import com.paylink.notifications.infrastructure.persistence.entity.NotificationEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link NotificationEntity}. */
public interface NotificationJpaRepository extends JpaRepository<NotificationEntity, UUID> {

  boolean existsByEventIdAndChannel(UUID eventId, String channel);

  List<NotificationEntity> findByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
      String status, Instant now, Pageable pageable);

  List<NotificationEntity> findByPaymentIdOrderByCreatedAtDesc(UUID paymentId);

  List<NotificationEntity> findByCustomerIdOrderByCreatedAtDesc(
      UUID customerId, Pageable pageable);
}
