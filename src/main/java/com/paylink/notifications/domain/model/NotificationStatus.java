package com.paylink.notifications.domain.model;

/** Delivery lifecycle states for a notification. */
public enum NotificationStatus {
  PENDING,
  SENT,
  FAILED,
  UNDELIVERED;

  /** Returns true when transitioning from this state to {@code next} is permitted. */
  public boolean canTransitionTo(NotificationStatus next) {
    if (next == null) {
      return false;
    }
    return switch (this) {
      case PENDING -> next == SENT || next == FAILED;
      case FAILED -> next == SENT || next == FAILED || next == UNDELIVERED;
      case SENT, UNDELIVERED -> false;
    };
  }

  /** Returns true when no further delivery or retry transitions are allowed. */
  public boolean isTerminal() {
    return this == SENT || this == UNDELIVERED;
  }
}
