package com.paylink.notifications.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link Notification} and {@link NotificationStatus} lifecycle rules. */
class NotificationTest {

  private static final Instant T0 = Instant.parse("2026-12-18T10:00:00Z");

  private static Notification newPendingNotification(NotificationType type, String reasonCode) {
    return Notification.createPending(
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        NotificationChannel.SMS,
        type,
        reasonCode,
        new RenderedNotificationMessage(null, "Payment PL-20261218-123456 status update"),
        T0);
  }

  @Test
  void createPendingInitializesPendingStateWithZeroRetries() {
    Notification notification =
        newPendingNotification(NotificationType.PAYMENT_COMPLETED, null);

    assertEquals(NotificationStatus.PENDING, notification.getStatus());
    assertEquals(0, notification.getRetryCount());
    assertEquals("PAYMENT_COMPLETED", notification.templateCode());
    assertNull(notification.getNextRetryAt());
    assertNull(notification.getLastError());
    assertEquals(T0, notification.getCreatedAt());
    assertEquals(T0, notification.getUpdatedAt());
    assertFalse(notification.isRetryDue(T0));
  }

  @Test
  void createPendingRejectsMissingRequiredFieldsAndInvalidReconstitutedInvariants() {
    RenderedNotificationMessage message = new RenderedNotificationMessage(null, "Paid");

    assertThrows(
        NullPointerException.class,
        () ->
            Notification.createPending(
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                UUID.randomUUID(),
                NotificationChannel.SMS,
                NotificationType.PAYMENT_COMPLETED,
                null,
                message,
                T0));

    assertThrows(
        IllegalArgumentException.class,
        () ->
            Notification.reconstitute(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                NotificationChannel.PUSH,
                NotificationType.PAYMENT_FAILED,
                "BILLER_DECLINED",
                new RenderedNotificationMessage("Payment Failed", "Payment failed"),
                NotificationStatus.PENDING,
                1,
                null,
                null,
                T0,
                T0));

    assertThrows(
        IllegalArgumentException.class,
        () ->
            Notification.reconstitute(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                NotificationChannel.PUSH,
                NotificationType.PAYMENT_COMPLETED,
                null,
                new RenderedNotificationMessage("Payment Completed", "Payment completed"),
                NotificationStatus.SENT,
                0,
                T0.plusSeconds(60),
                null,
                T0,
                T0));
  }

  @Test
  void statusTransitionMatrixAllowsOnlyValidTransitions() {
    assertTrue(NotificationStatus.PENDING.canTransitionTo(NotificationStatus.SENT));
    assertTrue(NotificationStatus.PENDING.canTransitionTo(NotificationStatus.FAILED));
    assertFalse(NotificationStatus.PENDING.canTransitionTo(NotificationStatus.UNDELIVERED));
    assertFalse(NotificationStatus.PENDING.canTransitionTo(NotificationStatus.PENDING));

    assertTrue(NotificationStatus.FAILED.canTransitionTo(NotificationStatus.SENT));
    assertTrue(NotificationStatus.FAILED.canTransitionTo(NotificationStatus.FAILED));
    assertTrue(NotificationStatus.FAILED.canTransitionTo(NotificationStatus.UNDELIVERED));
    assertFalse(NotificationStatus.FAILED.canTransitionTo(NotificationStatus.PENDING));

    for (NotificationStatus next : NotificationStatus.values()) {
      assertFalse(NotificationStatus.SENT.canTransitionTo(next));
      assertFalse(NotificationStatus.UNDELIVERED.canTransitionTo(next));
    }
    assertFalse(NotificationStatus.PENDING.canTransitionTo(null));
  }

  @Test
  void initialDeliverySuccessMarksSentWithZeroRetries() {
    Notification notification =
        newPendingNotification(NotificationType.PAYMENT_COMPLETED, null);
    Instant sentAt = T0.plusSeconds(2);

    notification.markSent(sentAt);

    assertEquals(NotificationStatus.SENT, notification.getStatus());
    assertEquals(0, notification.getRetryCount());
    assertNull(notification.getNextRetryAt());
    assertNull(notification.getLastError());
    assertEquals(sentAt, notification.getUpdatedAt());

    assertThrows(
        IllegalStateException.class,
        () -> notification.markSent(sentAt.plusSeconds(5)));
    assertThrows(
        IllegalStateException.class,
        () ->
            notification.recordFailure(
                "Late error", sentAt.plusSeconds(5), RetryPolicy.standard()));
  }

  @Test
  void retriesThreeTimesThenTransitionsToUndeliveredOnThirdRetryFailure() {
    Notification notification =
        newPendingNotification(NotificationType.PAYMENT_FAILED, "BILLER_DECLINED");
    RetryPolicy policy = RetryPolicy.standard();

    // Initial attempt fails -> FAILED, retryCount = 0, scheduled in 1 minute
    notification.recordFailure("Gateway timeout", T0, policy);
    assertEquals(NotificationStatus.FAILED, notification.getStatus());
    assertEquals(0, notification.getRetryCount());
    assertEquals(T0.plus(Duration.ofMinutes(1)), notification.getNextRetryAt());
    assertEquals("Gateway timeout", notification.getLastError());
    assertFalse(notification.isRetryDue(T0.plusSeconds(30)));
    assertTrue(notification.isRetryDue(T0.plus(Duration.ofMinutes(1))));

    // Retry 1 fails -> FAILED, retryCount = 1, scheduled in 5 minutes
    Instant retry1At = T0.plus(Duration.ofMinutes(1));
    notification.recordFailure("Still unavailable", retry1At, policy);
    assertEquals(NotificationStatus.FAILED, notification.getStatus());
    assertEquals(1, notification.getRetryCount());
    assertEquals(retry1At.plus(Duration.ofMinutes(5)), notification.getNextRetryAt());

    // Retry 2 fails -> FAILED, retryCount = 2, scheduled in 15 minutes
    Instant retry2At = retry1At.plus(Duration.ofMinutes(5));
    notification.recordFailure("Connection refused", retry2At, policy);
    assertEquals(NotificationStatus.FAILED, notification.getStatus());
    assertEquals(2, notification.getRetryCount());
    assertEquals(retry2At.plus(Duration.ofMinutes(15)), notification.getNextRetryAt());

    // Retry 3 fails -> UNDELIVERED, retryCount = 3, no further retries scheduled
    Instant retry3At = retry2At.plus(Duration.ofMinutes(15));
    notification.recordFailure("Permanent failure", retry3At, policy);
    assertEquals(NotificationStatus.UNDELIVERED, notification.getStatus());
    assertEquals(3, notification.getRetryCount());
    assertNull(notification.getNextRetryAt());
    assertEquals("Permanent failure", notification.getLastError());
    assertFalse(notification.isRetryDue(retry3At.plus(Duration.ofHours(1))));

    assertThrows(IllegalStateException.class, () -> notification.markSent(retry3At));
    assertThrows(
        IllegalStateException.class,
        () -> notification.recordFailure("Extra retry", retry3At, policy));
  }

  @Test
  void deliverySuccessAfterRetryMarksSentAndClearsErrorAndSchedule() {
    Notification notification =
        newPendingNotification(NotificationType.PAYMENT_COMPLETED, null);
    RetryPolicy policy = RetryPolicy.standard();

    notification.recordFailure("Temporary SMS error", T0, policy);
    Instant retry1At = T0.plus(Duration.ofMinutes(1));
    notification.recordFailure("Temporary SMS error 2", retry1At, policy);
    assertEquals(1, notification.getRetryCount());

    Instant retry2At = retry1At.plus(Duration.ofMinutes(5));
    notification.markSent(retry2At);

    assertEquals(NotificationStatus.SENT, notification.getStatus());
    assertEquals(2, notification.getRetryCount());
    assertNull(notification.getNextRetryAt());
    assertNull(notification.getLastError());
    assertEquals(retry2At, notification.getUpdatedAt());
  }

  @Test
  void zeroMaxRetriesPolicyTransitionsDirectlyToUndeliveredOnInitialFailure() {
    Notification notification =
        newPendingNotification(NotificationType.PAYMENT_COMPLETED, null);
    RetryPolicy noRetryPolicy = new RetryPolicy(0, List.of());

    notification.recordFailure("Immediate failure", T0, noRetryPolicy);

    assertEquals(NotificationStatus.UNDELIVERED, notification.getStatus());
    assertEquals(0, notification.getRetryCount());
    assertNull(notification.getNextRetryAt());
  }
}
