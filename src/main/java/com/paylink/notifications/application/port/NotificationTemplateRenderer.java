package com.paylink.notifications.application.port;

import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.NotificationType;
import com.paylink.notifications.domain.model.RenderedNotificationMessage;
import java.util.Map;

/** Driven port for selecting and rendering a notification template. */
public interface NotificationTemplateRenderer {

  /**
   * Selects the template for {@code type} and {@code channel} and substitutes {@code parameters}.
   */
  RenderedNotificationMessage render(
      NotificationType type, NotificationChannel channel, Map<String, String> parameters);
}
