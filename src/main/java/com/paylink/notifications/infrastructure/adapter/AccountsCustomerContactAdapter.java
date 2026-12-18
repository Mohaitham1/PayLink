package com.paylink.notifications.infrastructure.adapter;

import com.paylink.accounts.application.port.CustomerNotificationContactPort;
import com.paylink.notifications.application.port.CustomerContactPort;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Notifications infrastructure adapter delegating customer contact lookups to the public Accounts
 * port {@link CustomerNotificationContactPort}.
 */
@Component
public class AccountsCustomerContactAdapter implements CustomerContactPort {

  private final CustomerNotificationContactPort accountsContactPort;

  /** Creates the adapter. */
  public AccountsCustomerContactAdapter(CustomerNotificationContactPort accountsContactPort) {
    this.accountsContactPort =
        Objects.requireNonNull(accountsContactPort, "accountsContactPort must not be null");
  }

  @Override
  public Optional<CustomerContact> findCustomerContact(UUID customerId) {
    if (customerId == null) {
      return Optional.empty();
    }
    return accountsContactPort
        .findCustomerContact(customerId)
        .map(
            contact ->
                new CustomerContact(
                    contact.customerId(), contact.phoneNumber(), contact.pushEnabled()));
  }
}
