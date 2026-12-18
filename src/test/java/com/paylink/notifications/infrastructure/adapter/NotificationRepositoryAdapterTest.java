package com.paylink.notifications.infrastructure.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.notifications.domain.model.Notification;
import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.NotificationStatus;
import com.paylink.notifications.domain.model.NotificationType;
import com.paylink.notifications.domain.model.RenderedNotificationMessage;
import com.paylink.notifications.infrastructure.persistence.entity.NotificationEntity;
import com.paylink.notifications.infrastructure.persistence.repository.NotificationJpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

/** Unit tests for {@link NotificationRepositoryAdapter}. */
@ExtendWith(MockitoExtension.class)
class NotificationRepositoryAdapterTest {

  private static final Instant T0 = Instant.parse("2026-12-18T10:00:00Z");

  @Mock private NotificationJpaRepository jpaRepository;

  @InjectMocks private NotificationRepositoryAdapter adapter;

  @Test
  void savesAndReconstitutesNotificationWithRenderedMessageAndRetryState() {
    UUID id = UUID.randomUUID();
    UUID eventId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();
    UUID paymentId = UUID.randomUUID();
    Instant nextRetry = T0.plusSeconds(60);

    Notification domain =
        Notification.reconstitute(
            id,
            eventId,
            customerId,
            paymentId,
            NotificationChannel.PUSH,
            NotificationType.PAYMENT_FAILED,
            "BILLER_DECLINED",
            new RenderedNotificationMessage("Payment Failed", "Payment PL-123 failed."),
            NotificationStatus.FAILED,
            1,
            nextRetry,
            "Gateway 503",
            T0,
            T0.plusSeconds(5));

    when(jpaRepository.saveAndFlush(any(NotificationEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));

    final Notification saved = adapter.save(domain);

    ArgumentCaptor<NotificationEntity> captor = ArgumentCaptor.forClass(NotificationEntity.class);
    verify(jpaRepository).saveAndFlush(captor.capture());
    NotificationEntity entity = captor.getValue();

    assertEquals(id, entity.getId());
    assertEquals(eventId, entity.getEventId());
    assertEquals("PUSH", entity.getChannel());
    assertEquals("PAYMENT_FAILED", entity.getTemplateCode());
    assertEquals("BILLER_DECLINED", entity.getReasonCode());
    assertEquals("Payment Failed", entity.getRenderedTitle());
    assertEquals("Payment PL-123 failed.", entity.getRenderedMessage());
    assertEquals("FAILED", entity.getStatus());
    assertEquals(1, entity.getRetryCount());
    assertEquals(nextRetry, entity.getNextRetryAt());
    assertEquals("Gateway 503", entity.getLastError());

    assertEquals(NotificationStatus.FAILED, saved.getStatus());
    assertEquals("Payment Failed", saved.getMessage().title());
    assertEquals("Payment PL-123 failed.", saved.getMessage().body());
    assertEquals(1, saved.getRetryCount());
    assertEquals(nextRetry, saved.getNextRetryAt());
  }

  @Test
  void propagatesDatabaseIdempotencyConstraintViolationOnDuplicateEventAndChannel() {
    Notification domain =
        Notification.createPending(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            NotificationChannel.SMS,
            NotificationType.PAYMENT_COMPLETED,
            null,
            new RenderedNotificationMessage(null, "Paid"),
            T0);

    when(jpaRepository.saveAndFlush(any(NotificationEntity.class)))
        .thenThrow(new DataIntegrityViolationException("UX_NOTIFICATIONS_EVENT_CHANNEL"));

    assertThrows(DataIntegrityViolationException.class, () -> adapter.save(domain));
  }

  @Test
  void checksEventIdAndChannelExistenceAndHandlesNulls() {
    UUID eventId = UUID.randomUUID();
    when(jpaRepository.existsByEventIdAndChannel(eventId, "SMS")).thenReturn(true);

    assertTrue(adapter.existsByEventIdAndChannel(eventId, NotificationChannel.SMS));
    assertFalse(adapter.existsByEventIdAndChannel(null, NotificationChannel.SMS));
    assertFalse(adapter.existsByEventIdAndChannel(eventId, null));
  }

  @Test
  void queriesDueRetriesPaymentNotificationsAndCustomerHistory() {
    UUID customerId = UUID.randomUUID();
    UUID paymentId = UUID.randomUUID();
    NotificationEntity entity = sampleEntity(customerId, paymentId);

    when(jpaRepository.findById(entity.getId())).thenReturn(Optional.of(entity));
    when(jpaRepository.findByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
            "FAILED", T0, PageRequest.of(0, 10)))
        .thenReturn(List.of(entity));
    when(jpaRepository.findByPaymentIdOrderByCreatedAtDesc(paymentId)).thenReturn(List.of(entity));
    when(jpaRepository.findByCustomerIdOrderByCreatedAtDesc(customerId, PageRequest.of(0, 20)))
        .thenReturn(List.of(entity));

    assertTrue(adapter.findById(entity.getId()).isPresent());
    assertEquals(1, adapter.findDueRetries(T0, 10).size());
    assertEquals(1, adapter.findByPaymentId(paymentId).size());
    assertEquals(1, adapter.findRecentByCustomerId(customerId, 20).size());

    assertThrows(IllegalArgumentException.class, () -> adapter.findDueRetries(T0, 0));
    assertThrows(
        IllegalArgumentException.class, () -> adapter.findRecentByCustomerId(customerId, -1));
  }

  private static NotificationEntity sampleEntity(UUID customerId, UUID paymentId) {
    return new NotificationEntity(
        UUID.randomUUID(),
        UUID.randomUUID(),
        customerId,
        paymentId,
        "SMS",
        "PAYMENT_COMPLETED",
        null,
        null,
        "Payment completed",
        "FAILED",
        0,
        T0,
        "Timeout",
        T0,
        T0);
  }
}
