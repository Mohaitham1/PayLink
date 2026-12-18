package com.paylink.notifications.infrastructure.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.paylink.accounts.application.port.CustomerNotificationContactPort;
import com.paylink.accounts.application.port.CustomerNotificationContactPort.CustomerNotificationContact;
import com.paylink.notifications.application.port.CustomerContactPort.CustomerContact;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for {@link AccountsCustomerContactAdapter}. */
@ExtendWith(MockitoExtension.class)
class AccountsCustomerContactAdapterTest {

  @Mock private CustomerNotificationContactPort accountsContactPort;

  @InjectMocks private AccountsCustomerContactAdapter adapter;

  @Test
  void mapsAccountsContactToNotificationsCustomerContact() {
    UUID customerId = UUID.randomUUID();
    when(accountsContactPort.findCustomerContact(customerId))
        .thenReturn(Optional.of(new CustomerNotificationContact(customerId, "01012345678", true)));

    CustomerContact result = adapter.findCustomerContact(customerId).orElseThrow();

    assertEquals(customerId, result.customerId());
    assertEquals("01012345678", result.phoneNumber());
    assertTrue(result.pushEnabled());
  }

  @Test
  void handlesMissingCustomerAndNullIdSafely() {
    UUID missingId = UUID.randomUUID();
    when(accountsContactPort.findCustomerContact(missingId)).thenReturn(Optional.empty());

    assertTrue(adapter.findCustomerContact(missingId).isEmpty());
    assertFalse(adapter.findCustomerContact(null).isPresent());
    verify(accountsContactPort).findCustomerContact(missingId);
    verifyNoMoreInteractions(accountsContactPort);
  }
}
