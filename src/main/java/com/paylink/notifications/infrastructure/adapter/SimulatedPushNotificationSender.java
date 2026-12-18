package com.paylink.notifications.infrastructure.adapter;

import com.paylink.notifications.application.port.NotificationSender;
import com.paylink.notifications.domain.model.NotificationChannel;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Simulated Push notification sender adapter for local/academic environments.
 */
@Component
public class SimulatedPushNotificationSender implements NotificationSender {

  private static final Logger log = LoggerFactory.getLogger(SimulatedPushNotificationSender.class);

  private final boolean simulateFailure;

  /** Creates the simulated Push sender using configuration (defaults to delivery success). */
  @Autowired
  public SimulatedPushNotificationSender(
      @Value("${paylink.notifications.push.simulate-failure:false}") boolean simulateFailure) {
    this.simulateFailure = simulateFailure;
  }

  @Override
  public NotificationChannel channel() {
    return NotificationChannel.PUSH;
  }

  @Override
  public DeliveryResult send(DeliveryCommand command) {
    Objects.requireNonNull(command, "command must not be null");

    if (simulateFailure) {
      log.warn(
          "Simulated PUSH delivery failure notificationId={} customerId={}",
          command.notificationId(),
          command.customerId());
      return DeliveryResult.failed("Simulated push provider failure");
    }

    log.info(
        "Simulated PUSH delivered notificationId={} customerId={}",
        command.notificationId(),
        command.customerId());
    return DeliveryResult.succeeded();
  }
}
