package com.paylink.notifications.domain.model;

import java.util.List;

/** Business notification types supported by FR-22. */
public enum NotificationType {
  PAYMENT_COMPLETED,
  PAYMENT_FAILED;

  /** Returns the template code stored in persistence for this notification type. */
  public String templateCode() {
    return name();
  }

  /** Returns the delivery channels required for this notification type. */
  public List<NotificationChannel> channels() {
    return List.of(NotificationChannel.SMS, NotificationChannel.PUSH);
  }
}
