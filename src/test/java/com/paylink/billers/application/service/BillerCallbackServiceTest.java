package com.paylink.billers.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.billercatalog.application.service.BillerCatalogService;
import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.model.BillerCategory;
import com.paylink.billers.application.service.BillerCallbackService.CallbackResult;
import com.paylink.billers.application.service.BillerCallbackService.CallbackStatus;
import com.paylink.billers.domain.model.BillerContracts.BillerCallback;
import com.paylink.billers.domain.port.BillerAdapter;
import com.paylink.billers.infrastructure.persistence.entity.BillerCallbackEventEntity;
import com.paylink.billers.infrastructure.persistence.repository.BillerCallbackEventJpaRepository;
import com.paylink.shared.exception.DomainExceptions;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for callback de-duplication (Hard Case 6). */
@ExtendWith(MockitoExtension.class)
class BillerCallbackServiceTest {

  private static final String SECRET = "test-secret";
  private static final String BODY = "{\"reference\":\"PL-1\",\"status\":\"SUCCESS\"}";

  @Mock private BillerAdapterFactory adapterFactory;
  @Mock private BillerCatalogService catalogService;
  @Mock private BillerCallbackEventJpaRepository events;
  @Mock private BillerAdapter adapter;

  private BillerCallbackService service;
  private final UUID billerId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    service = new BillerCallbackService(adapterFactory, catalogService, events, SECRET);
  }

  private void stubParsing(boolean success) {
    when(adapterFactory.getAdapter("TOPUPNET")).thenReturn(adapter);
    when(adapter.parseCallback(BODY)).thenReturn(new BillerCallback("PL-1", success, null));
    when(catalogService.findBillerByCode("TOPUPNET"))
        .thenReturn(
            new Biller(billerId, "TOPUPNET", "TopUpNet", "REST", BillerCategory.MOBILE, true));
  }

  @Test
  void wrongSecretIsRejected() {
    assertThrows(
        DomainExceptions.UnauthorizedRequestException.class,
        () -> service.handle("TOPUPNET", "wrong", BODY));
    verify(events, never()).saveAndFlush(any());
  }

  @Test
  void firstSuccessCallbackIsNew() {
    stubParsing(true);
    when(events.existsByBillerIdAndCallbackReference(billerId, "PL-1:SUCCESS")).thenReturn(false);
    when(events.existsByBillerIdAndCallbackReference(billerId, "PL-1:FAILED")).thenReturn(false);

    CallbackResult result = service.handle("TOPUPNET", SECRET, BODY);

    assertEquals(CallbackStatus.NEW, result.status());
    verify(events).saveAndFlush(any(BillerCallbackEventEntity.class));
  }

  @Test
  void hardCase6SecondSuccessCallbackIsAduplicateAndStoresNothing() {
    stubParsing(true);
    when(events.existsByBillerIdAndCallbackReference(billerId, "PL-1:SUCCESS")).thenReturn(true);

    CallbackResult result = service.handle("TOPUPNET", SECRET, BODY);

    assertEquals(CallbackStatus.DUPLICATE, result.status());
    verify(events, never()).saveAndFlush(any());
  }

  @Test
  void contradictingCallbackIsAconflict() {
    stubParsing(true);
    when(events.existsByBillerIdAndCallbackReference(billerId, "PL-1:SUCCESS")).thenReturn(false);
    when(events.existsByBillerIdAndCallbackReference(billerId, "PL-1:FAILED")).thenReturn(true);

    CallbackResult result = service.handle("TOPUPNET", SECRET, BODY);

    assertEquals(CallbackStatus.CONFLICT, result.status());
    verify(events).saveAndFlush(any(BillerCallbackEventEntity.class));
  }
}