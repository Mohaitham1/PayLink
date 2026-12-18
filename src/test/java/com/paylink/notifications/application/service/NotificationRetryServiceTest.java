package com.paylink.notifications.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.paylink.notifications.application.port.CustomerContactPort;
import com.paylink.notifications.application.port.CustomerContactPort.CustomerContact;
import com.paylink.notifications.application.port.NotificationRepository;
import com.paylink.notifications.application.port.NotificationSender;
import com.paylink.notifications.application.port.NotificationSender.DeliveryResult;
import com.paylink.notifications.domain.model.Notification;
import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.NotificationStatus;
import com.paylink.notifications.domain.model.NotificationType;
import com.paylink.notifications.domain.model.RenderedNotificationMessage;
import com.paylink.notifications.domain.model.RetryPolicy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for {@link NotificationRetryService}. */
@ExtendWith(MockitoExtension.class)
class NotificationRetryServiceTest {

  private static final Instant T0 = Instant.parse("2026-12-18T10:00:00Z");
  private static final Instant RETRY_TIME = T0.plus(Duration.ofMinutes(1));
  private static final Clock FIXED_CLOCK = Clock.fixed(RETRY_TIME, ZoneOffset.UTC);

  @Mock private NotificationRepository repository;
  @Mock private CustomerContactPort customerContactPort;
  @Mock private NotificationSender smsSender;
  @Mock private NotificationSender pushSender;

  private NotificationRetryService retryService;

  @BeforeEach
  void setUp() {
    when(smsSender.channel()).thenReturn(NotificationChannel.SMS);
    when(pushSender.channel()).thenReturn(NotificationChannel.PUSH);
    retryService =
        new NotificationRetryService(
            repository,
            customerContactPort,
            List.of(smsSender, pushSender),
            RetryPolicy.standard(),
            FIXED_CLOCK);
    clearInvocations(smsSender, pushSender);
  }

  @Test
  void successfulRetryTransitionsNotificationToSent() {
    UUID customerId = UUID.randomUUID();
    Notification failed =
        Notification.reconstitute(
            UUID.randomUUID(),
            UUID.randomUUID(),
            customerId,
            UUID.randomUUID(),
            NotificationChannel.SMS,
            NotificationType.PAYMENT_COMPLETED,
            null,
            new RenderedNotificationMessage(null, "Payment completed"),
            NotificationStatus.FAILED,
            0,
            RETRY_TIME,
            "Provider timeout",
            T0,
            T0);

    when(repository.findDueRetries(RETRY_TIME, 50)).thenReturn(List.of(failed));
    when(customerContactPort.findCustomerContact(customerId))
        .thenReturn(Optional.of(new CustomerContact(customerId, "01012345678", true)));
    when(smsSender.send(any())).thenReturn(DeliveryResult.succeeded());
    when(repository.save(failed)).thenReturn(failed);

    int processed = retryService.processDueRetries();

    assertEquals(1, processed);
    assertEquals(NotificationStatus.SENT, failed.getStatus());
    assertEquals(1, failed.getRetryCount());
    assertNull(failed.getNextRetryAt());
    assertNull(failed.getLastError());
    verify(repository).save(failed);
  }

  @Test
  void failedRetryIncrementsRetryCountAndSchedulesNextAttempt() {
    UUID customerId = UUID.randomUUID();
    Notification failed =
        Notification.reconstitute(
            UUID.randomUUID(),
            UUID.randomUUID(),
            customerId,
            UUID.randomUUID(),
            NotificationChannel.PUSH,
            NotificationType.PAYMENT_FAILED,
            "BILLER_DECLINED",
            new RenderedNotificationMessage("Payment Failed", "Payment failed"),
            NotificationStatus.FAILED,
            0,
            RETRY_TIME,
            "Initial failure",
            T0,
            T0);

    when(repository.findDueRetries(RETRY_TIME, 50)).thenReturn(List.of(failed));
    when(customerContactPort.findCustomerContact(customerId))
        .thenReturn(Optional.of(new CustomerContact(customerId, "01012345678", true)));
    when(pushSender.send(any())).thenReturn(DeliveryResult.failed("Push gateway 503"));
    when(repository.save(failed)).thenReturn(failed);

    int processed = retryService.processDueRetries();

    assertEquals(1, processed);
    assertEquals(NotificationStatus.FAILED, failed.getStatus());
    assertEquals(1, failed.getRetryCount());
    assertEquals(RETRY_TIME.plus(Duration.ofMinutes(5)), failed.getNextRetryAt());
    assertEquals("Push gateway 503", failed.getLastError());
    verify(repository).save(failed);
  }

  @Test
  void thirdRetryFailureTransitionsNotificationToUndelivered() {
    UUID customerId = UUID.randomUUID();
    Notification failedTwice =
        Notification.reconstitute(
            UUID.randomUUID(),
            UUID.randomUUID(),
            customerId,
            UUID.randomUUID(),
            NotificationChannel.SMS,
            NotificationType.PAYMENT_COMPLETED,
            null,
            new RenderedNotificationMessage(null, "Payment completed"),
            NotificationStatus.FAILED,
            2,
            RETRY_TIME,
            "Second retry failure",
            T0,
            T0);

    when(repository.findDueRetries(RETRY_TIME, 50)).thenReturn(List.of(failedTwice));
    when(customerContactPort.findCustomerContact(customerId))
        .thenReturn(Optional.of(new CustomerContact(customerId, "01012345678", true)));
    when(smsSender.send(any())).thenReturn(DeliveryResult.failed("Third retry failure"));
    when(repository.save(failedTwice)).thenReturn(failedTwice);

    int processed = retryService.processDueRetries();

    assertEquals(1, processed);
    assertEquals(NotificationStatus.UNDELIVERED, failedTwice.getStatus());
    assertEquals(3, failedTwice.getRetryCount());
    assertNull(failedTwice.getNextRetryAt());
    assertEquals("Third retry failure", failedTwice.getLastError());
    verify(repository).save(failedTwice);
  }

  @Test
  void excludesSentUndeliveredPendingAndNotYetDueNotificationsFromRetries() {
    UUID customerId = UUID.randomUUID();
    RenderedNotificationMessage message = new RenderedNotificationMessage("Title", "Body");

    Notification sent =
        Notification.reconstitute(
            UUID.randomUUID(),
            UUID.randomUUID(),
            customerId,
            UUID.randomUUID(),
            NotificationChannel.SMS,
            NotificationType.PAYMENT_COMPLETED,
            null,
            message,
            NotificationStatus.SENT,
            1,
            null,
            null,
            T0,
            T0);

    Notification undelivered =
        Notification.reconstitute(
            UUID.randomUUID(),
            UUID.randomUUID(),
            customerId,
            UUID.randomUUID(),
            NotificationChannel.PUSH,
            NotificationType.PAYMENT_FAILED,
            "BILLER_DECLINED",
            message,
            NotificationStatus.UNDELIVERED,
            3,
            null,
            "Exhausted",
            T0,
            T0);

    Notification pending =
        Notification.createPending(
            UUID.randomUUID(),
            UUID.randomUUID(),
            customerId,
            UUID.randomUUID(),
            NotificationChannel.SMS,
            NotificationType.PAYMENT_COMPLETED,
            null,
            message,
            T0);

    Notification notYetDue =
        Notification.reconstitute(
            UUID.randomUUID(),
            UUID.randomUUID(),
            customerId,
            UUID.randomUUID(),
            NotificationChannel.SMS,
            NotificationType.PAYMENT_COMPLETED,
            null,
            message,
            NotificationStatus.FAILED,
            0,
            RETRY_TIME.plusSeconds(30),
            "Earlier error",
            T0,
            T0);

    when(repository.findDueRetries(RETRY_TIME, 50))
        .thenReturn(List.of(sent, undelivered, pending, notYetDue));

    int processed = retryService.processDueRetries();

    assertEquals(0, processed);
    verifyNoInteractions(customerContactPort, smsSender, pushSender);
    verify(repository, never()).save(any());
  }
}
