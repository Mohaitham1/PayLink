package com.paylink.accounts.application.service;

import com.paylink.accounts.application.port.CustomerNotificationContactPort;
import com.paylink.accounts.infrastructure.persistence.entity.CustomerEntity;
import com.paylink.accounts.infrastructure.persistence.repository.CustomerJpaRepository;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Accounts application service implementing {@link CustomerNotificationContactPort} without
 * exposing internal JPA entities or repositories to other modules.
 *
 * <p>Because the current {@code CUSTOMERS} schema does not store a per-customer push opt-in column
 * or device token, {@code pushEnabled} is governed by an explicit configuration policy ({@code
 * paylink.accounts.default-push-enabled}, defaulting to {@code false} in code) rather than silently
 * assuming opt-in.
 */
@Service
public class CustomerNotificationContactService implements CustomerNotificationContactPort {

  private final CustomerJpaRepository customerRepository;
  private final boolean defaultPushEnabled;

  /** Creates the contact lookup service. */
  public CustomerNotificationContactService(
      CustomerJpaRepository customerRepository,
      @Value("${paylink.accounts.default-push-enabled:false}") boolean defaultPushEnabled) {
    this.customerRepository =
        Objects.requireNonNull(customerRepository, "customerRepository must not be null");
    this.defaultPushEnabled = defaultPushEnabled;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<CustomerNotificationContact> findCustomerContact(UUID customerId) {
    if (customerId == null) {
      return Optional.empty();
    }
    return customerRepository.findById(customerId).map(this::toContact);
  }

  private CustomerNotificationContact toContact(CustomerEntity customer) {
    return new CustomerNotificationContact(
        customer.getId(), customer.getPhoneNumber(), defaultPushEnabled);
  }
}
