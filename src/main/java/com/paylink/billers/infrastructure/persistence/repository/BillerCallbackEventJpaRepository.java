package com.paylink.billers.infrastructure.persistence.repository;

import com.paylink.billers.infrastructure.persistence.entity.BillerCallbackEventEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for biller callback events. */
public interface BillerCallbackEventJpaRepository
    extends JpaRepository<BillerCallbackEventEntity, UUID> {

  Optional<BillerCallbackEventEntity> findByBillerIdAndCallbackReference(
      UUID billerId, String callbackReference);
}