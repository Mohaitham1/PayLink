package com.paylink.accounts.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.paylink.accounts.application.port.CustomerNotificationContactPort.CustomerNotificationContact;
import com.paylink.accounts.infrastructure.persistence.entity.CustomerEntity;
import com.paylink.accounts.infrastructure.persistence.repository.CustomerJpaRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for {@link CustomerNotificationContactService}. */
@ExtendWith(MockitoExtension.class)
class CustomerNotificationContactServiceTest {

  @Mock private CustomerJpaRepository customerRepository;

  @Test
  void returnsCustomerPhoneAndConfiguredPushPreference() {
    UUID customerId = UUID.randomUUID();
    CustomerEntity entity =
        new CustomerEntity(customerId, "Sara Ahmed", " 01012345678 ", "hash", "BASIC", "ACTIVE");
    when(customerRepository.findById(customerId)).thenReturn(Optional.of(entity));

    CustomerNotificationContactService enabledService =
        new CustomerNotificationContactService(customerRepository, true);
    CustomerNotificationContact contact =
        enabledService.findCustomerContact(customerId).orElseThrow();

    assertEquals(customerId, contact.customerId());
    assertEquals("01012345678", contact.phoneNumber());
    assertTrue(contact.pushEnabled());

    CustomerNotificationContactService disabledService =
        new CustomerNotificationContactService(customerRepository, false);
    assertFalse(disabledService.findCustomerContact(customerId).orElseThrow().pushEnabled());
  }

  @Test
  void handlesMissingCustomerNullIdAndBlankPhoneSafely() {
    UUID missingId = UUID.randomUUID();
    UUID blankPhoneId = UUID.randomUUID();
    when(customerRepository.findById(missingId)).thenReturn(Optional.empty());
    when(customerRepository.findById(blankPhoneId))
        .thenReturn(
            Optional.of(
                new CustomerEntity(blankPhoneId, "No Phone", "   ", "hash", "BASIC", "ACTIVE")));

    CustomerNotificationContactService service =
        new CustomerNotificationContactService(customerRepository, false);

    assertTrue(service.findCustomerContact(null).isEmpty());
    assertTrue(service.findCustomerContact(missingId).isEmpty());

    CustomerNotificationContact blankPhoneContact =
        service.findCustomerContact(blankPhoneId).orElseThrow();
    assertNull(blankPhoneContact.phoneNumber());
    assertFalse(blankPhoneContact.pushEnabled());
  }
}
