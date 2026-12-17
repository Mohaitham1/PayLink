package com.paylink.billercatalog.infrastructure.persistence.repository;

import com.paylink.billercatalog.infrastructure.persistence.entity.BillerEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for billers. */
public interface BillerJpaRepository extends JpaRepository<BillerEntity, UUID> {

  Optional<BillerEntity> findByCode(String code);

  boolean existsByCode(String code);
}