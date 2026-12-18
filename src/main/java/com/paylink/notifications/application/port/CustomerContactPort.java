package com.paylink.notifications.application.port;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port for retrieving customer delivery contact details without directly accessing the
 * Accounts module's persistence layer.
 */
public interface CustomerContactPort {

  /** Finds contact details for {@code customerId}, or empty when unavailable. */
  Optional<CustomerContact> findCustomerContact(UUID customerId);

  /**
   * Contact details required to route SMS and Push notifications.
   *
   * @param customerId customer identifier
   * @param phoneNumber customer mobile number (nullable if missing)
   * @param pushEnabled true when the customer can receive push notifications
   */
  record CustomerContact(UUID customerId, String phoneNumber, boolean pushEnabled) {

    /** Validates and normalizes contact fields. */
    public CustomerContact {
      Objects.requireNonNull(customerId, "customerId must not be null");
      phoneNumber = (phoneNumber == null || phoneNumber.isBlank()) ? null : phoneNumber.trim();
    }
  }
}
