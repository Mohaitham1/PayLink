package com.paylink.payments.infrastructure.persistence.repository;

import com.paylink.payments.infrastructure.persistence.entity.IdempotencyEntity;
import com.paylink.payments.infrastructure.persistence.entity.IdempotencyId;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Defines IdempotencyJpaRepository for the PayLink module.
 */
public interface IdempotencyJpaRepository extends JpaRepository<IdempotencyEntity, IdempotencyId> {}
