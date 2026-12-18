package com.paylink.notifications.infrastructure.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.NotificationType;
import com.paylink.notifications.domain.model.RenderedNotificationMessage;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link InMemoryNotificationTemplateRenderer}. */
class InMemoryNotificationTemplateRendererTest {

  private final InMemoryNotificationTemplateRenderer renderer =
      new InMemoryNotificationTemplateRenderer();

  @Test
  void rendersCompletedSmsAndPushTemplates() {
    Map<String, String> params =
        Map.of(
            "reference", "PL-20261218-123456",
            "billerName", "ElectroCo",
            "amount", "352.50");

    RenderedNotificationMessage sms =
        renderer.render(NotificationType.PAYMENT_COMPLETED, NotificationChannel.SMS, params);
    assertNull(sms.title());
    assertTrue(sms.body().contains("PL-20261218-123456"));
    assertTrue(sms.body().contains("ElectroCo"));
    assertTrue(sms.body().contains("352.50"));

    RenderedNotificationMessage push =
        renderer.render(NotificationType.PAYMENT_COMPLETED, NotificationChannel.PUSH, params);
    assertEquals("Payment Completed", push.title());
    assertTrue(push.body().contains("PL-20261218-123456"));
    assertTrue(push.body().contains("ElectroCo"));
    assertTrue(push.body().contains("352.50"));
  }

  @Test
  void rendersFailedSmsAndPushTemplates() {
    Map<String, String> params =
        Map.of(
            "reference", "PL-20261218-654321",
            "billerName", "AquaCo",
            "amount", "122.50",
            "reason", "BILLER_DECLINED");

    RenderedNotificationMessage sms =
        renderer.render(NotificationType.PAYMENT_FAILED, NotificationChannel.SMS, params);
    assertNull(sms.title());
    assertTrue(sms.body().contains("BILLER_DECLINED"));
    assertTrue(sms.body().contains("AquaCo"));

    RenderedNotificationMessage push =
        renderer.render(NotificationType.PAYMENT_FAILED, NotificationChannel.PUSH, params);
    assertEquals("Payment Failed", push.title());
    assertTrue(push.body().contains("BILLER_DECLINED"));
    assertTrue(push.body().contains("122.50"));
  }

  @Test
  void rejectsMissingParameters() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            renderer.render(
                NotificationType.PAYMENT_FAILED,
                NotificationChannel.SMS,
                Map.of("reference", "PL-1", "billerName", "ElectroCo", "amount", "50.00")));
  }
}
