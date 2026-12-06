package com.paylink.shared.audit.repository;

import com.paylink.shared.audit.entity.AuditLogEntryEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence repository for audit log entries. */
public interface AuditLogJpaRepository extends JpaRepository<AuditLogEntryEntity, UUID> {}
