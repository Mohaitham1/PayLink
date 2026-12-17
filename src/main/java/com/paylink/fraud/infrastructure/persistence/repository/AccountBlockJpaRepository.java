package com.paylink.fraud.infrastructure.persistence.repository;

import com.paylink.fraud.infrastructure.persistence.entity.AccountBlockEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Defines AccountBlockJpaRepository for the PayLink module.
 */
public interface AccountBlockJpaRepository extends JpaRepository<AccountBlockEntity, UUID> {
  List<AccountBlockEntity> findByAccountTypeAndAccountIdAndActiveTrue(
      String type, UUID accountId);
}
