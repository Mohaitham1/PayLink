
package com.paylink.accounts.infrastructure.persistence.repository;

import com.paylink.accounts.infrastructure.persistence.entity.HoldEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for wallet holds. */
public interface HoldJpaRepository extends JpaRepository<HoldEntity, UUID> {

  Optional<HoldEntity> findByPaymentId(UUID paymentId);
}
