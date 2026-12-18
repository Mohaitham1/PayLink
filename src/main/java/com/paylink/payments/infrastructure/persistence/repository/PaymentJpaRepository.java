package com.paylink.payments.infrastructure.persistence.repository;

import com.paylink.payments.infrastructure.persistence.entity.PaymentEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Defines PaymentJpaRepository for the PayLink module.
 */
public interface PaymentJpaRepository extends JpaRepository<PaymentEntity, UUID> {
  Optional<PaymentEntity> findByReference(String reference);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select payment from PaymentEntity payment where payment.id = :id")
  Optional<PaymentEntity> findByIdForUpdate(@Param("id") UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select payment from PaymentEntity payment where payment.reference = :reference")
  Optional<PaymentEntity> findByReferenceForUpdate(@Param("reference") String reference);

  List<PaymentEntity> findTop50ByCustomerIdOrderByCreatedAtDesc(UUID customerId);

  List<PaymentEntity> findTop50ByAgentIdOrderByCreatedAtDesc(UUID agentId);

  List<PaymentEntity> findByCustomerIdAndCreatedAtGreaterThanEqual(UUID customerId, Instant since);

  List<PaymentEntity> findByAgentIdAndCreatedAtGreaterThanEqual(UUID agentId, Instant since);

  long countByCustomerIdAndCreatedAtGreaterThanEqual(UUID customerId, Instant since);

  long countByAgentIdAndCreatedAtGreaterThanEqual(UUID agentId, Instant since);

  java.util.Optional<PaymentEntity> findByIdAndCustomerId(UUID id, UUID customerId);

  java.util.Optional<PaymentEntity> findByIdAndAgentId(UUID id, UUID agentId);

  List<PaymentEntity> findByBillerServiceIdInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
      java.util.Collection<UUID> billerServiceIds, Instant fromInclusive, Instant toExclusive);
}
