package com.paylink.notifications.infrastructure.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paylink.notifications.application.port.NotificationSender.DeliveryCommand;
import com.paylink.notifications.application.port.NotificationSender.DeliveryResult;
import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.RenderedNotificationMessage;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Unit tests for simulated SMS and Push notification sender adapters. */
class SimulatedNotificationSendersTest {

  @Test
  void smsSenderHandlesSuccessFailureAndMasksPhoneNumber() {
    SimulatedSmsNotificationSender succeeding = new SimulatedSmsNotificationSender(false);
    SimulatedSmsNotificationSender failing = new SimulatedSmsNotificationSender(true);

    DeliveryCommand command =
        new DeliveryCommand(
            UUID.randomUUID(),
            UUID.randomUUID(),
            "01012345678",
            new RenderedNotificationMessage(null, "Paid"));

    assertEquals(NotificationChannel.SMS, succeeding.channel());
    assertTrue(succeeding.send(command).delivered());

    DeliveryResult failedResult = failing.send(command);
    assertFalse(failedResult.delivered());
    assertEquals("Simulated SMS provider failure", failedResult.errorMessage());

    assertEquals("010****5678", SimulatedSmsNotificationSender.maskDestination("01012345678"));
    assertEquals("****", SimulatedSmsNotificationSender.maskDestination("1234"));
  }

  @Test
  void pushSenderHandlesSuccessAndFailure() {
    SimulatedPushNotificationSender succeeding = new SimulatedPushNotificationSender(false);
    SimulatedPushNotificationSender failing = new SimulatedPushNotificationSender(true);
    UUID customerId = UUID.randomUUID();

    DeliveryCommand command =
        new DeliveryCommand(
            UUID.randomUUID(),
            customerId,
            customerId.toString(),
            new RenderedNotificationMessage("Payment Completed", "Done"));

    assertEquals(NotificationChannel.PUSH, succeeding.channel());
    assertTrue(succeeding.send(command).delivered());

    DeliveryResult failedResult = failing.send(command);
    assertFalse(failedResult.delivered());
    assertEquals("Simulated push provider failure", failedResult.errorMessage());
  }
}
