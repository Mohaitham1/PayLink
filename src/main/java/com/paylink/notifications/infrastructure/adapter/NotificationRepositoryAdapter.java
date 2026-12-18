package com.paylink.notifications.infrastructure.adapter;

import com.paylink.notifications.application.port.NotificationRepository;
import com.paylink.notifications.domain.model.Notification;
import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.NotificationStatus;
import com.paylink.notifications.domain.model.NotificationType;
import com.paylink.notifications.domain.model.RenderedNotificationMessage;
import com.paylink.notifications.infrastructure.persistence.entity.NotificationEntity;
import com.paylink.notifications.infrastructure.persistence.repository.NotificationJpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Persistence adapter connecting {@link NotificationRepository} to Spring Data JPA. */
@Repository
public class NotificationRepositoryAdapter implements NotificationRepository {

  private final NotificationJpaRepository jpaRepository;

  /** Creates the repository adapter. */
  public NotificationRepositoryAdapter(NotificationJpaRepository jpaRepository) {
    this.jpaRepository =
        Objects.requireNonNull(jpaRepository, "jpaRepository must not be null");
  }

  @Override
  @Transactional
  public Notification save(Notification notification) {
    Objects.requireNonNull(notification, "notification must not be null");
    NotificationEntity saved = jpaRepository.saveAndFlush(toEntity(notification));
    return toDomain(saved);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Notification> findById(UUID notificationId) {
    Objects.requireNonNull(notificationId, "notificationId must not be null");
    return jpaRepository.findById(notificationId).map(this::toDomain);
  }

  @Override
  @Transactional(readOnly = true)
  public boolean existsByEventIdAndChannel(UUID eventId, NotificationChannel channel) {
    if (eventId == null || channel == null) {
      return false;
    }
    return jpaRepository.existsByEventIdAndChannel(eventId, channel.name());
  }

  @Override
  @Transactional(readOnly = true)
  public List<Notification> findDueRetries(Instant now, int limit) {
    Objects.requireNonNull(now, "now must not be null");
    if (limit <= 0) {
      throw new IllegalArgumentException("limit must be positive");
    }
    return jpaRepository
        .findByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
            NotificationStatus.FAILED.name(), now, PageRequest.of(0, limit))
        .stream()
        .map(this::toDomain)
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public List<Notification> findByPaymentId(UUID paymentId) {
    Objects.requireNonNull(paymentId, "paymentId must not be null");
    return jpaRepository.findByPaymentIdOrderByCreatedAtDesc(paymentId).stream()
        .map(this::toDomain)
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public List<Notification> findRecentByCustomerId(UUID customerId, int limit) {
    Objects.requireNonNull(customerId, "customerId must not be null");
    if (limit <= 0) {
      throw new IllegalArgumentException("limit must be positive");
    }
    return jpaRepository
        .findByCustomerIdOrderByCreatedAtDesc(customerId, PageRequest.of(0, limit))
        .stream()
        .map(this::toDomain)
        .toList();
  }

  private NotificationEntity toEntity(Notification notification) {
    return new NotificationEntity(
        notification.getId(),
        notification.getEventId(),
        notification.getCustomerId(),
        notification.getPaymentId(),
        notification.getChannel().name(),
        notification.templateCode(),
        truncate(notification.getReasonCode(), 100),
        truncate(notification.getMessage().title(), 200),
        truncate(notification.getMessage().body(), 1000),
        notification.getStatus().name(),
        notification.getRetryCount(),
        notification.getNextRetryAt(),
        truncate(notification.getLastError(), 500),
        notification.getCreatedAt(),
        notification.getUpdatedAt());
  }

  private Notification toDomain(NotificationEntity entity) {
    String body =
        (entity.getRenderedMessage() == null || entity.getRenderedMessage().isBlank())
            ? entity.getTemplateCode()
            : entity.getRenderedMessage();
    return Notification.reconstitute(
        entity.getId(),
        entity.getEventId(),
        entity.getCustomerId(),
        entity.getPaymentId(),
        NotificationChannel.valueOf(entity.getChannel()),
        NotificationType.valueOf(entity.getTemplateCode()),
        entity.getReasonCode(),
        new RenderedNotificationMessage(entity.getRenderedTitle(), body),
        NotificationStatus.valueOf(entity.getStatus()),
        entity.getRetryCount(),
        entity.getNextRetryAt(),
        entity.getLastError(),
        entity.getCreatedAt(),
        entity.getUpdatedAt());
  }

  private static String truncate(String value, int maxLength) {
    if (value == null) {
      return null;
    }
    return value.length() <= maxLength ? value : value.substring(0, maxLength);
  }
}
