package com.paylink.shared.audit.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.shared.audit.entity.AuditLogEntryEntity;
import com.paylink.shared.audit.repository.AuditLogJpaRepository;
import jakarta.persistence.Column;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for the shared audit log service. */
@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

  @Mock private AuditLogJpaRepository auditLogRepository;

  @InjectMocks private AuditLogService auditLogService;

  @Test
  void recordPersistsAuditEntry() {
    UUID entityId = UUID.randomUUID();
    when(auditLogRepository.save(any(AuditLogEntryEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    auditLogService.record(
        "customer-123|CUSTOMER",
        "WALLET_TOP_UP",
        "WALLET",
        entityId,
        new BigDecimal("50.00"),
        "CUSTOMER_TOP_UP",
        "Top up reference",
        null);

    ArgumentCaptor<AuditLogEntryEntity> captor = ArgumentCaptor.forClass(AuditLogEntryEntity.class);
    verify(auditLogRepository).save(captor.capture());

    AuditLogEntryEntity saved = captor.getValue();
    assertNotNull(saved.getId());
    assertEquals("customer-123|CUSTOMER", saved.getActor());
    assertEquals("WALLET_TOP_UP", saved.getAction());
    assertEquals("WALLET", saved.getEntityType());
    assertEquals(entityId, saved.getEntityId());
    assertEquals(new BigDecimal("50.00"), saved.getAmount());
    assertEquals("CUSTOMER_TOP_UP", saved.getReasonCode());
    assertEquals("Top up reference", saved.getReason());
    assertNotNull(saved.getCreatedAt());
  }

  @Test
  void recordRequiresReasonForManualAdminAction() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            auditLogService.record(
                "admin-123|ADMIN",
                "UPDATE_FEE",
                "FEE_CONFIG",
                UUID.randomUUID(),
                null,
                "FEE_UPDATED",
                null,
                "{\"before\":{\"fee\":1.00},\"after\":{\"fee\":2.00}}"));

    verify(auditLogRepository, never()).save(any(AuditLogEntryEntity.class));
  }

  @Test
  void recordRejectsBlankActor() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            auditLogService.record(" ", "ACTION", "WALLET", null, null, "REASON_CODE", null, null));

    verify(auditLogRepository, never()).save(any(AuditLogEntryEntity.class));
  }

  @Test
  void auditEntityIsMarkedImmutableWithNonUpdatableColumns() {
    assertNotNull(AuditLogEntryEntity.class.getAnnotation(Immutable.class));
    for (Field field : AuditLogEntryEntity.class.getDeclaredFields()) {
      Column column = field.getAnnotation(Column.class);
      if (column != null) {
        assertEquals(false, column.updatable(), "Column must be non-updatable: " + field.getName());
      }
    }
  }
}
