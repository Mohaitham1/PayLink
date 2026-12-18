package com.paylink.notifications.domain.model;

/**
 * Rendered notification content ready to be sent by a channel adapter.
 *
 * @param title optional title (typically used by push notifications, null for SMS)
 * @param body non-blank rendered message body
 */
public record RenderedNotificationMessage(String title, String body) {

  /** Validates and normalizes the rendered message content. */
  public RenderedNotificationMessage {
    title = (title == null || title.isBlank()) ? null : title.trim();
    if (body == null || body.isBlank()) {
      throw new IllegalArgumentException("body must not be blank");
    }
    body = body.trim();
  }
}
