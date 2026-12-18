package com.paylink.notifications.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.paylink.notifications.application.model.NotificationView;
import com.paylink.notifications.application.port.NotificationRepository;
import com.paylink.notifications.domain.model.Notification;
import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.NotificationType;
import com.paylink.notifications.domain.model.RenderedNotificationMessage;
import com.paylink.shared.exception.DomainExceptions;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for {@link NotificationQueryService}. */
@ExtendWith(MockitoExtension.class)
class NotificationQueryServiceTest {

  private static final Instant T0 = Instant.parse("2026-12-18T10:00:00Z");

  @Mock private NotificationRepository repository;

  @InjectMocks private NotificationQueryService queryService;

  @Test
  void customerRetrievesOwnNotificationsAndPaymentNotifications() {
    UUID customerId = UUID.randomUUID();
    UUID paymentId = UUID.randomUUID();
    Notification notification = sampleNotification(customerId, paymentId);

    when(repository.findRecentByCustomerId(customerId, 50)).thenReturn(List.of(notification));
    when(repository.findByPaymentId(paymentId)).thenReturn(List.of(notification));
    when(repository.findById(notification.getId())).thenReturn(Optional.of(notification));

    List<NotificationView> recent = queryService.getCustomerNotifications(customerId);
    List<NotificationView> byPayment =
        queryService.getPaymentNotifications(paymentId, customerId, "CUSTOMER");
    NotificationView single =
        queryService.getNotification(notification.getId(), customerId, "CUSTOMER");

    assertEquals(1, recent.size());
    assertEquals(notification.getId(), byPayment.getFirst().id());
    assertEquals("SMS body", single.body());
  }

  @Test
  void enforcesRoleAndOwnershipOnNotificationQueries() {
    UUID ownerId = UUID.randomUUID();
    UUID otherCustomerId = UUID.randomUUID();
    UUID paymentId = UUID.randomUUID();
    Notification notification = sampleNotification(ownerId, paymentId);

    when(repository.findByPaymentId(paymentId)).thenReturn(List.of(notification));
    when(repository.findById(notification.getId())).thenReturn(Optional.of(notification));

    assertThrows(
        DomainExceptions.ForbiddenRequestException.class,
        () -> queryService.getPaymentNotifications(paymentId, otherCustomerId, "CUSTOMER"));
    assertThrows(
        DomainExceptions.ForbiddenRequestException.class,
        () -> queryService.getNotification(notification.getId(), otherCustomerId, "CUSTOMER"));
    assertThrows(
        DomainExceptions.ForbiddenRequestException.class,
        () -> queryService.getPaymentNotifications(paymentId, ownerId, "AGENT"));
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> queryService.getCustomerNotifications(ownerId, 0));

    assertEquals(1, queryService.getPaymentNotifications(paymentId, ownerId, "SUPPORT").size());
    assertEquals(
        notification.getId(),
        queryService.getNotification(notification.getId(), ownerId, "ADMIN").id());
  }

  @Test
  void throwsNotFoundWhenNotificationDoesNotExist() {
    UUID missingId = UUID.randomUUID();
    when(repository.findById(missingId)).thenReturn(Optional.empty());

    assertThrows(
        DomainExceptions.NotFoundRequestException.class,
        () -> queryService.getNotification(missingId, UUID.randomUUID(), "SUPPORT"));
  }

  private static Notification sampleNotification(UUID customerId, UUID paymentId) {
    return Notification.createPending(
        UUID.randomUUID(),
        UUID.randomUUID(),
        customerId,
        paymentId,
        NotificationChannel.SMS,
        NotificationType.PAYMENT_COMPLETED,
        null,
        new RenderedNotificationMessage(null, "SMS body"),
        T0);
  }
}
