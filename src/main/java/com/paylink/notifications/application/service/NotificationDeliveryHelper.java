package com.paylink.notifications.application.service;

import com.paylink.notifications.application.port.CustomerContactPort;
import com.paylink.notifications.application.port.CustomerContactPort.CustomerContact;
import com.paylink.notifications.application.port.NotificationRepository;
import com.paylink.notifications.application.port.NotificationSender;
import com.paylink.notifications.application.port.NotificationSender.DeliveryCommand;
import com.paylink.notifications.application.port.NotificationSender.DeliveryResult;
import com.paylink.notifications.domain.model.Notification;
import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.RetryPolicy;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shared package-private helper that executes channel delivery and records the outcome on a
 * {@link Notification} without duplicating sender lookup or failure-handling logic across services.
 */
final class NotificationDeliveryHelper {

  private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryHelper.class);

  private final NotificationRepository repository;
  private final CustomerContactPort customerContactPort;
  private final Map<NotificationChannel, NotificationSender> sendersByChannel;
  private final RetryPolicy retryPolicy;
  private final Clock clock;

  NotificationDeliveryHelper(
      NotificationRepository repository,
      CustomerContactPort customerContactPort,
      List<NotificationSender> senders,
      RetryPolicy retryPolicy,
      Clock clock) {
    this.repository = Objects.requireNonNull(repository, "repository must not be null");
    this.customerContactPort =
        Objects.requireNonNull(customerContactPort, "customerContactPort must not be null");
    Objects.requireNonNull(senders, "senders must not be null");
    this.retryPolicy = Objects.requireNonNull(retryPolicy, "retryPolicy must not be null");
    this.clock = Objects.requireNonNull(clock, "clock must not be null");

    Map<NotificationChannel, NotificationSender> map = new EnumMap<>(NotificationChannel.class);
    for (NotificationSender sender : senders) {
      Objects.requireNonNull(sender, "sender must not be null");
      NotificationChannel channel =
          Objects.requireNonNull(sender.channel(), "sender channel must not be null");
      if (map.put(channel, sender) != null) {
        throw new IllegalArgumentException("Duplicate NotificationSender for channel: " + channel);
      }
    }
    this.sendersByChannel = Map.copyOf(map);
  }

  Optional<CustomerContact> loadContactSafely(java.util.UUID customerId) {
    try {
      return customerContactPort.findCustomerContact(customerId);
    } catch (RuntimeException exception) {
      log.warn("Failed to fetch customer contact for customerId={}", customerId, exception);
      return Optional.empty();
    }
  }

  Notification attemptDelivery(Notification notification, Optional<CustomerContact> contactOpt) {
    Instant now = clock.instant();
    NotificationChannel channel = notification.getChannel();
    NotificationSender sender = sendersByChannel.get(channel);

    if (sender == null) {
      notification.recordFailure(
          "No notification sender configured for channel " + channel, now, retryPolicy);
      return repository.save(notification);
    }

    String destination = resolveDestination(notification, channel, contactOpt);
    if (destination == null) {
      notification.recordFailure(
          "Customer contact information is missing for channel " + channel, now, retryPolicy);
      return repository.save(notification);
    }

    DeliveryResult result;
    try {
      result =
          sender.send(
              new DeliveryCommand(
                  notification.getId(),
                  notification.getCustomerId(),
                  destination,
                  notification.getMessage()));
      if (result == null) {
        result = DeliveryResult.failed("Notification sender returned no result");
      }
    } catch (RuntimeException exception) {
      log.warn(
          "Notification delivery threw exception for notificationId={} channel={}",
          notification.getId(),
          channel,
          exception);
      String error =
          exception.getMessage() == null || exception.getMessage().isBlank()
              ? exception.getClass().getSimpleName()
              : exception.getMessage();
      result = DeliveryResult.failed(error);
    }

    if (result.delivered()) {
      notification.markSent(now);
    } else {
      notification.recordFailure(result.errorMessage(), now, retryPolicy);
    }
    return repository.save(notification);
  }

  private static String resolveDestination(
      Notification notification,
      NotificationChannel channel,
      Optional<CustomerContact> contactOpt) {
    if (contactOpt.isEmpty()) {
      return null;
    }
    CustomerContact contact = contactOpt.get();
    return switch (channel) {
      case SMS -> contact.phoneNumber();
      case PUSH -> contact.pushEnabled() ? notification.getCustomerId().toString() : null;
    };
  }
}
