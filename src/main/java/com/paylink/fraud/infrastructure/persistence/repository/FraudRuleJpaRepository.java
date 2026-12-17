package com.paylink.fraud.infrastructure.persistence.repository;

import com.paylink.fraud.infrastructure.persistence.entity.FraudRuleEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Defines FraudRuleJpaRepository for the PayLink module.
 */
public interface FraudRuleJpaRepository extends JpaRepository<FraudRuleEntity, UUID> {
  List<FraudRuleEntity> findByActiveTrueOrderByPriorityAsc();
}
