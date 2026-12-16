package com.paylink.fees.infrastructure.persistence.repository;

import com.paylink.fees.infrastructure.persistence.entity.CommissionEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** JPA repository for agent commissions. */
public interface CommissionJpaRepository
    extends JpaRepository<CommissionEntity, UUID> {

  boolean existsByPaymentId(UUID paymentId);
}