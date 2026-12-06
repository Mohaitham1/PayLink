package com.paylink.shared.audit.service;

import com.paylink.shared.audit.entity.AuditLogEntryEntity;
import com.paylink.shared.audit.repository.AuditLogJpaRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records auditable business and administrative actions in the caller's transaction.
 *
 * <p>Call this service from a transactional application service so the audit row commits or rolls
 * back together with the business change.
 */
@Service
public class AuditLogService {

  private final AuditLogJpaRepository auditLogRepository;

  public AuditLogService(AuditLogJpaRepository auditLogRepository) {
    this.auditLogRepository = auditLogRepository;
  }

  /**
   * Persists an audit record in the active business transaction.
   *
   * @param actor account id and role (id|ROLE), or SYSTEM|component name
   * @param action stable action code such as WALLET_TOP_UP
   * @param entityType stable entity type such as WALLET
   * @param entityId affected entity identifier, when available
   * @param amount monetary amount, when applicable
   * @param reasonCode stable reason code from the owning module's approved list
   * @param reason mandatory free text for manual admin/support actions
   * @param detailsJson before/after values for configuration changes, when applicable
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void record(
      String actor,
      String action,
      String entityType,
      UUID entityId,
      BigDecimal amount,
      String reasonCode,
      String reason,
      String detailsJson) {
    String normalizedActor = requireText(actor, "actor", 150);
    if (!normalizedActor.contains("|")) {
      throw new IllegalArgumentException("actor must include an identifier and role");
    }

    auditLogRepository.save(
        new AuditLogEntryEntity(
            UUID.randomUUID(),
            normalizedActor,
            requireText(action, "action", 100),
            requireText(entityType, "entityType", 100),
            entityId,
            amount,
            requireText(reasonCode, "reasonCode", 100),
            normalizeReason(normalizedActor, reason),
            detailsJson,
            Instant.now().truncatedTo(ChronoUnit.MILLIS)));
  }

  private String requireText(String value, String fieldName, int maxLength) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(fieldName + " must not be blank");
    }

    String normalized = value.trim();
    if (normalized.length() > maxLength) {
      throw new IllegalArgumentException(fieldName + " exceeds " + maxLength + " characters");
    }
    return normalized;
  }

  private String normalizeReason(String actor, String reason) {
    boolean manualPrivilegedAction =
        actor.endsWith("|ADMIN") || actor.endsWith("|SUPPORT");

    if (manualPrivilegedAction) {
      return requireText(reason, "reason", 1000);
    }
    return requireOptionalText(reason, "reason", 1000);
  }

  private String requireOptionalText(String value, String fieldName, int maxLength) {
    if (value == null) {
      return null;
    }
    return requireText(value, fieldName, maxLength);
  }
}
