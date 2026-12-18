package com.paylink.notifications.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link MessageTemplate}, {@link RenderedNotificationMessage}, and types. */
class MessageTemplateTest {

  @Test
  void notificationTypesSupportSmsAndPushChannels() {
    assertEquals(
        List.of(NotificationChannel.SMS, NotificationChannel.PUSH),
        NotificationType.PAYMENT_COMPLETED.channels());
    assertEquals(
        List.of(NotificationChannel.SMS, NotificationChannel.PUSH),
        NotificationType.PAYMENT_FAILED.channels());
    assertEquals("PAYMENT_COMPLETED", NotificationType.PAYMENT_COMPLETED.templateCode());
    assertEquals("PAYMENT_FAILED", NotificationType.PAYMENT_FAILED.templateCode());
  }

  @Test
  void rendersCompletedSmsAndPushTemplates() {
    MessageTemplate smsTemplate =
        new MessageTemplate(
            NotificationType.PAYMENT_COMPLETED,
            NotificationChannel.SMS,
            "en",
            null,
            "PayLink: Payment {reference} for {billerName} ({amount} EGP) succeeded.");
    MessageTemplate pushTemplate =
        new MessageTemplate(
            NotificationType.PAYMENT_COMPLETED,
            NotificationChannel.PUSH,
            "en",
            "Payment Completed",
            "Your {billerName} payment {reference} of {amount} EGP is completed.");

    Map<String, String> params =
        Map.of("reference", "PL-20261218-123456", "billerName", "ElectroCo", "amount", "352.50");

    RenderedNotificationMessage sms = smsTemplate.render(params);
    assertNull(sms.title());
    assertEquals(
        "PayLink: Payment PL-20261218-123456 for ElectroCo (352.50 EGP) succeeded.",
        sms.body());

    RenderedNotificationMessage push = pushTemplate.render(params);
    assertEquals("Payment Completed", push.title());
    assertEquals(
        "Your ElectroCo payment PL-20261218-123456 of 352.50 EGP is completed.",
        push.body());
  }

  @Test
  void rendersFailedTemplateAndHandlesSpecialCharactersSafely() {
    MessageTemplate failedTemplate =
        new MessageTemplate(
            NotificationType.PAYMENT_FAILED,
            NotificationChannel.PUSH,
            "en",
            "Payment Failed",
            "Payment {reference} failed ({reason}). Held funds were released.");

    RenderedNotificationMessage rendered =
        failedTemplate.render(
            Map.of("reference", "PL-20261218-999999", "reason", "BILLER_DECLINED $100"));

    assertEquals("Payment Failed", rendered.title());
    assertEquals(
        "Payment PL-20261218-999999 failed (BILLER_DECLINED $100). Held funds were released.",
        rendered.body());
  }

  @Test
  void validatesTemplateConstraintsAndMissingParameters() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new MessageTemplate(
                NotificationType.PAYMENT_COMPLETED,
                NotificationChannel.PUSH,
                "en",
                " ",
                "Body"));

    assertThrows(
        IllegalArgumentException.class,
        () -> new RenderedNotificationMessage("Title", "   "));

    MessageTemplate template =
        new MessageTemplate(
            NotificationType.PAYMENT_FAILED,
            NotificationChannel.SMS,
            "en",
            null,
            "Payment {reference} failed: {reason}");

    assertThrows(
        IllegalArgumentException.class,
        () -> template.render(Map.of("reference", "PL-1")));
  }
}
