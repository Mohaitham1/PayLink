package com.paylink.billers.infrastructure.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.billers.application.port.BillerCallbackPort.RegistrationStatus;
import com.paylink.billers.infrastructure.persistence.entity.BillerCallbackEventEntity;
import com.paylink.billers.infrastructure.persistence.repository.BillerCallbackEventJpaRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for callback event registration (Hard Case 6). */
@ExtendWith(MockitoExtension.class)
class BillerCallbackPortAdapterTest {

  @Mock private BillerCallbackEventJpaRepository events;

  @InjectMocks private BillerCallbackPortAdapter adapter;

  private final UUID billerId = UUID.randomUUID();
  private final UUID paymentId = UUID.randomUUID();

  private BillerCallbackEventEntity storedEvent() {
    return new BillerCallbackEventEntity(
        UUID.randomUUID(), billerId, paymentId, "CB-1", "hash-1", "PROCESSED");
  }

  @Test
  void firstCallbackIsRegistered() {
    when(events.findByBillerIdAndCallbackReference(billerId, "CB-1"))
        .thenReturn(Optional.empty());

    var result = adapter.register(billerId, paymentId, "CB-1", "hash-1");

    assertEquals(RegistrationStatus.REGISTERED, result.status());
    verify(events).saveAndFlush(any(BillerCallbackEventEntity.class));
  }

  @Test
  void hardCase6SecondIdenticalCallbackIsAduplicateAndInsertsNothing() {
    BillerCallbackEventEntity stored = storedEvent();
    when(events.findByBillerIdAndCallbackReference(billerId, "CB-1"))
        .thenReturn(Optional.of(stored));

    var result = adapter.register(billerId, paymentId, "CB-1", "hash-1");

    assertEquals(RegistrationStatus.DUPLICATE, result.status());
    assertEquals("DUPLICATE", stored.getProcessingStatus());
    verify(events, never()).saveAndFlush(any());
  }

  @Test
  void sameReferenceWithAdifferentPayloadIsAconflict() {
    BillerCallbackEventEntity stored = storedEvent();
    when(events.findByBillerIdAndCallbackReference(billerId, "CB-1"))
        .thenReturn(Optional.of(stored));

    var result = adapter.register(billerId, paymentId, "CB-1", "hash-2");

    assertEquals(RegistrationStatus.CONFLICT, result.status());
    assertEquals("CONFLICT", stored.getProcessingStatus());
  }

  @Test
  void markStatusUpdatesTheStoredEvent() {
    BillerCallbackEventEntity stored = storedEvent();
    when(events.findByBillerIdAndCallbackReference(billerId, "CB-1"))
        .thenReturn(Optional.of(stored));

    adapter.markStatus(billerId, "CB-1", "PROCESSED");

    assertEquals("PROCESSED", stored.getProcessingStatus());
  }
}