package com.paylink.reconciliation.infrastructure.persistence.repository;

import com.paylink.reconciliation.infrastructure.persistence.entity.SettlementLineEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link SettlementLineEntity}. */
public interface SettlementLineJpaRepository extends JpaRepository<SettlementLineEntity, UUID> {

  List<SettlementLineEntity> findBySettlementFileId(UUID settlementFileId);
}
