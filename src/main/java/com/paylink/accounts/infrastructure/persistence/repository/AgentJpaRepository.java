package com.paylink.accounts.infrastructure.persistence.repository;

import com.paylink.accounts.infrastructure.persistence.entity.AgentEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for agents. */
public interface AgentJpaRepository extends JpaRepository<AgentEntity, UUID> {

  boolean existsByTerminalId(String terminalId);

  Optional<AgentEntity> findByTerminalId(String terminalId);
}
