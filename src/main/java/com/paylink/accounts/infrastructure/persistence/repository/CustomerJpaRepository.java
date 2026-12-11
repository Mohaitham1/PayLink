package com.paylink.accounts.infrastructure.persistence.repository;

import com.paylink.accounts.infrastructure.persistence.entity.CustomerEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for customers. */
public interface CustomerJpaRepository extends JpaRepository<CustomerEntity, UUID> {

  boolean existsByPhoneNumber(String phoneNumber);

  Optional<CustomerEntity> findByPhoneNumber(String phoneNumber);
}
