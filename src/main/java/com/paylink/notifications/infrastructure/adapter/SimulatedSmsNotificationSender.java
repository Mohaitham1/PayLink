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
 * Simulated SMS notification sender adapter for local/academic environments. Masks recipient
 * phone numbers in logs to avoid exposing personal data.
 */
@Component
public class SimulatedSmsNotificationSender implements NotificationSender {

  private static final Logger log = LoggerFactory.getLogger(SimulatedSmsNotificationSender.class);

  private final boolean simulateFailure;

  /** Creates the simulated SMS sender using configuration (defaults to delivery success). */
  @Autowired
  public SimulatedSmsNotificationSender(
      @Value("${paylink.notifications.sms.simulate-failure:false}") boolean simulateFailure) {
    this.simulateFailure = simulateFailure;
  }

  @Override
  public NotificationChannel channel() {
    return NotificationChannel.SMS;
  }

  @Override
  public DeliveryResult send(DeliveryCommand command) {
    Objects.requireNonNull(command, "command must not be null");
    String maskedPhone = maskDestination(command.destination());

    if (simulateFailure) {
      log.warn(
          "Simulated SMS delivery failure notificationId={} customerId={} to={}",
          command.notificationId(),
          command.customerId(),
          maskedPhone);
      return DeliveryResult.failed("Simulated SMS provider failure");
    }

    log.info(
        "Simulated SMS delivered notificationId={} customerId={} to={}",
        command.notificationId(),
        command.customerId(),
        maskedPhone);
    return DeliveryResult.succeeded();
  }

  static String maskDestination(String destination) {
    if (destination == null || destination.length() <= 4) {
      return "****";
    }
    int prefixLength = destination.length() > 7 ? 3 : 1;
    int suffixLength = 4;
    int maskedCount = Math.max(2, destination.length() - prefixLength - suffixLength);
    return destination.substring(0, prefixLength)
        + "*".repeat(maskedCount)
        + destination.substring(destination.length() - suffixLength);
  }
}
