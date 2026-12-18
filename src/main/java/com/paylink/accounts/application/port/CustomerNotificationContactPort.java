package com.paylink.accounts.application.port;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Public Accounts contract exposing customer contact details for Notifications. */
public interface CustomerNotificationContactPort {

  /** Returns contact details for {@code customerId}, or empty if the customer does not exist. */
  Optional<CustomerNotificationContact> findCustomerContact(UUID customerId);

  /**
   * Customer contact details owned by Accounts.
   *
   * @param customerId customer identifier
   * @param phoneNumber normalized phone number, or null if absent
   * @param pushEnabled whether push notifications are enabled for the customer
   */
  record CustomerNotificationContact(UUID customerId, String phoneNumber, boolean pushEnabled) {

    /** Validates and normalizes contact fields. */
    public CustomerNotificationContact {
      Objects.requireNonNull(customerId, "customerId must not be null");
      phoneNumber = (phoneNumber == null || phoneNumber.isBlank()) ? null : phoneNumber.trim();
    }
  }
}
