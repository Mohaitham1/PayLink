package com.paylink.notifications.application.service;

import com.paylink.notifications.application.model.NotificationView;
import com.paylink.notifications.application.port.NotificationRepository;
import com.paylink.notifications.domain.model.Notification;
import com.paylink.shared.exception.DomainExceptions;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only application service for retrieving notification records. */
@Service
@Transactional(readOnly = true)
public class NotificationQueryService {

  private static final int DEFAULT_LIMIT = 50;
  private static final int MAX_LIMIT = 100;

  private final NotificationRepository repository;

  /** Creates the query service. */
  public NotificationQueryService(NotificationRepository repository) {
    this.repository = repository;
  }

  /** Returns recent notifications for {@code customerId} using the default limit. */
  public List<NotificationView> getCustomerNotifications(UUID customerId) {
    return getCustomerNotifications(customerId, DEFAULT_LIMIT);
  }

  /** Returns up to {@code limit} recent notifications for {@code customerId}. */
  public List<NotificationView> getCustomerNotifications(UUID customerId, int limit) {
    if (customerId == null) {
      throw new DomainExceptions.BadRequestException("customerId must not be null");
    }
    if (limit <= 0 || limit > MAX_LIMIT) {
      throw new DomainExceptions.BadRequestException(
          "limit must be between 1 and " + MAX_LIMIT);
    }
    return repository.findRecentByCustomerId(customerId, limit).stream()
        .map(NotificationView::from)
        .toList();
  }

  /**
   * Returns notifications for {@code paymentId}. Customers may view only their own payment's
   * notifications; {@code SUPPORT} and {@code ADMIN} may view any payment's notifications.
   */
  public List<NotificationView> getPaymentNotifications(
      UUID paymentId, UUID actorId, String role) {
    if (paymentId == null || actorId == null || role == null || role.isBlank()) {
      throw new DomainExceptions.BadRequestException("paymentId, actorId, and role are required");
    }

    String normalizedRole = role.trim().toUpperCase(Locale.ROOT);
    if ("SUPPORT".equals(normalizedRole) || "ADMIN".equals(normalizedRole)) {
      return repository.findByPaymentId(paymentId).stream()
          .map(NotificationView::from)
          .toList();
    }

    if ("CUSTOMER".equals(normalizedRole)) {
      List<Notification> notifications = repository.findByPaymentId(paymentId);
      boolean ownsAll =
          notifications.stream().allMatch(n -> actorId.equals(n.getCustomerId()));
      if (!ownsAll) {
        throw new DomainExceptions.ForbiddenRequestException(
            "You are not allowed to access notifications for this payment");
      }
      return notifications.stream().map(NotificationView::from).toList();
    }

    throw new DomainExceptions.ForbiddenRequestException(
        "You are not allowed to access notifications");
  }

  /** Returns a single notification by id, enforcing customer ownership or support/admin access. */
  public NotificationView getNotification(UUID notificationId, UUID actorId, String role) {
    if (notificationId == null || actorId == null || role == null || role.isBlank()) {
      throw new DomainExceptions.BadRequestException(
          "notificationId, actorId, and role are required");
    }

    String normalizedRole = role.trim().toUpperCase(Locale.ROOT);
    if (!"CUSTOMER".equals(normalizedRole)
        && !"SUPPORT".equals(normalizedRole)
        && !"ADMIN".equals(normalizedRole)) {
      throw new DomainExceptions.ForbiddenRequestException(
          "You are not allowed to access notifications");
    }

    Notification notification =
        repository
            .findById(notificationId)
            .orElseThrow(
                () -> new DomainExceptions.NotFoundRequestException("Notification not found"));

    if ("CUSTOMER".equals(normalizedRole) && !actorId.equals(notification.getCustomerId())) {
      throw new DomainExceptions.ForbiddenRequestException(
          "You are not allowed to access this notification");
    }

    return NotificationView.from(notification);
  }
}
