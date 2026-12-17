package com.paylink.billercatalog.application.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.paylink.billercatalog.api.dto.BillerCatalogDtos.BillerResponse;
import com.paylink.billercatalog.domain.model.AmountSource;
import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.model.BillerCategory;
import com.paylink.billercatalog.domain.model.BillerService;
import com.paylink.billercatalog.domain.model.BillerServiceDetails;
import com.paylink.billercatalog.domain.model.RequiredInputField;
import com.paylink.billercatalog.domain.repository.BillerCatalogRepository;
import com.paylink.shared.exception.DomainExceptions;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for BillerCatalogService. */
@ExtendWith(MockitoExtension.class)
class BillerCatalogServiceTest {

  @Mock private BillerCatalogRepository repository;

  @InjectMocks private BillerCatalogService service;

  private Biller biller(String code, boolean active) {
    return new Biller(
        UUID.randomUUID(), code, code, "REST_JSON", BillerCategory.ELECTRICITY, active);
  }

  private BillerService catalogService(Biller biller, boolean active) {
    return new BillerService(
        UUID.randomUUID(),
        biller.id(),
        "Service",
        AmountSource.INQUIRY,
        new BigDecimal("5.00"),
        new BigDecimal("10000.00"),
        active);
  }

  private RequiredInputField meterField(UUID serviceId) {
    return new RequiredInputField(
        UUID.randomUUID(), serviceId, "meter_number", "Meter", "NUMBER", "^[0-9]{6,12}$");
  }

  @Test
  void customerListHidesDisabledBillersAndBillersWithoutActiveService() {
    Biller electro = biller("ELECTROCO", true);
    Biller aqua = biller("AQUACO", false);
    Biller topUp = biller("TOPUPNET", true);
    BillerService electroService = catalogService(electro, true);
    BillerService topUpService = catalogService(topUp, false);

    when(repository.findAllBillers()).thenReturn(List.of(electro, aqua, topUp));
    when(repository.findServicesByBillerId(electro.id())).thenReturn(List.of(electroService));
    when(repository.findServicesByBillerId(topUp.id())).thenReturn(List.of(topUpService));
    when(repository.findFieldsByServiceId(electroService.id()))
        .thenReturn(List.of(meterField(electroService.id())));

    List<BillerResponse> result = service.listActiveBillers();

    assertEquals(1, result.size());
    assertEquals("ELECTROCO", result.get(0).code());
  }

  @Test
  void emptyCatalogReturnsEmptyList() {
    when(repository.findAllBillers()).thenReturn(List.of());

    assertEquals(0, service.listActiveBillers().size());
  }

  @Test
  void payableServiceRejectsDisabledBiller() {
    Biller aqua = biller("AQUACO", false);
    BillerService aquaService = catalogService(aqua, true);
    when(repository.findServiceById(aquaService.id())).thenReturn(Optional.of(aquaService));
    when(repository.findBillerById(aqua.id())).thenReturn(Optional.of(aqua));

    DomainExceptions.UnprocessableRequestException exception =
        assertThrows(
            DomainExceptions.UnprocessableRequestException.class,
            () -> service.getPayableService(aquaService.id()));

    assertEquals("BILLER_DISABLED", exception.getMessage());
  }

  @Test
  void payableServiceRejectsDisabledService() {
    Biller electro = biller("ELECTROCO", true);
    BillerService disabled = catalogService(electro, false);
    when(repository.findServiceById(disabled.id())).thenReturn(Optional.of(disabled));
    when(repository.findBillerById(electro.id())).thenReturn(Optional.of(electro));

    DomainExceptions.UnprocessableRequestException exception =
        assertThrows(
            DomainExceptions.UnprocessableRequestException.class,
            () -> service.getPayableService(disabled.id()));

    assertEquals("SERVICE_DISABLED", exception.getMessage());
  }

  @Test
  void inputValidationAcceptsValidMeterAndRejectsBadOnes() {
    Biller electro = biller("ELECTROCO", true);
    BillerService electroService = catalogService(electro, true);
    BillerServiceDetails details =
        new BillerServiceDetails(
            electro, electroService, List.of(meterField(electroService.id())));

    assertDoesNotThrow(
        () -> service.validateInputValues(details, Map.of("meter_number", "12345678")));
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> service.validateInputValues(details, Map.of("meter_number", "12AB")));
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> service.validateInputValues(details, Map.of()));
  }
}