package com.paylink.notifications.application.service;

import com.paylink.notifications.application.port.CustomerContactPort;
import com.paylink.notifications.application.port.CustomerContactPort.CustomerContact;
import com.paylink.notifications.application.port.NotificationRepository;
import com.paylink.notifications.application.port.NotificationSender;
import com.paylink.notifications.domain.model.Notification;
import com.paylink.notifications.domain.model.NotificationStatus;
import com.paylink.notifications.domain.model.RetryPolicy;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Application service responsible for retrying failed notifications up to the configured retry
 * limit and transitioning exhausted notifications to {@link NotificationStatus#UNDELIVERED}.
 */
@Service
public class NotificationRetryService {

  private static final int DEFAULT_BATCH_SIZE = 50;
  private static final Logger log = LoggerFactory.getLogger(NotificationRetryService.class);

  private final NotificationRepository repository;
  private final NotificationDeliveryHelper deliveryHelper;
  private final RetryPolicy retryPolicy;
  private final Clock clock;

  /** Creates the retry service using the standard FR-23 retry policy and UTC clock. */
  @Autowired
  public NotificationRetryService(
      NotificationRepository repository,
      CustomerContactPort customerContactPort,
      List<NotificationSender> senders) {
    this(repository, customerContactPort, senders, RetryPolicy.standard(), Clock.systemUTC());
  }

  /** Creates the retry service with explicit retry policy and clock for testing. */
  public NotificationRetryService(
      NotificationRepository repository,
      CustomerContactPort customerContactPort,
      List<NotificationSender> senders,
      RetryPolicy retryPolicy,
      Clock clock) {
    this.repository = Objects.requireNonNull(repository, "repository must not be null");
    this.retryPolicy = Objects.requireNonNull(retryPolicy, "retryPolicy must not be null");
    this.clock = Objects.requireNonNull(clock, "clock must not be null");
    this.deliveryHelper =
        new NotificationDeliveryHelper(
            repository, customerContactPort, senders, retryPolicy, clock);
  }

  /** Processes due retries using the default batch size and returns the count attempted. */
  public int processDueRetries() {
    return processDueRetries(DEFAULT_BATCH_SIZE);
  }

  /**
   * Finds due {@link NotificationStatus#FAILED} notifications up to {@code batchSize}, retries
   * delivery, and updates status via domain state transitions.
   */
  public int processDueRetries(int batchSize) {
    if (batchSize <= 0) {
      throw new IllegalArgumentException("batchSize must be positive");
    }

    Instant now = clock.instant();
    List<Notification> candidates = repository.findDueRetries(now, batchSize);
    int processed = 0;

    for (Notification notification : candidates) {
      if (!isEligibleForRetry(notification, now)) {
        continue;
      }
      try {
        Optional<CustomerContact> contact =
            deliveryHelper.loadContactSafely(notification.getCustomerId());
        deliveryHelper.attemptDelivery(notification, contact);
        processed++;
      } catch (RuntimeException exception) {
        log.error(
            "Unexpected error while retrying notificationId={}",
            notification.getId(),
            exception);
      }
    }

    return processed;
  }

  private boolean isEligibleForRetry(Notification notification, Instant now) {
    if (notification == null) {
      return false;
    }
    if (notification.getStatus() != NotificationStatus.FAILED) {
      return false;
    }
    if (!notification.isRetryDue(now)) {
      return false;
    }
    return retryPolicy.canRetry(notification.getRetryCount());
  }
}
