package com.paylink.billercatalog.application.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.billercatalog.api.dto.BillerCatalogDtos.CreateBillerRequest;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.CreateServiceRequest;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.EditServiceRequest;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.InputFieldRequest;
import com.paylink.billercatalog.domain.model.AmountSource;
import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.model.BillerCategory;
import com.paylink.billercatalog.domain.model.BillerService;
import com.paylink.billercatalog.domain.repository.BillerCatalogRepository;
import com.paylink.billers.application.service.BillerAdapterFactory;
import com.paylink.shared.audit.service.AuditLogService;
import com.paylink.shared.exception.DomainExceptions;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

/** Unit tests for BillerAdminService. */
@ExtendWith(MockitoExtension.class)
class BillerAdminServiceTest {

  private static final String ADMIN = "11111111-1111-1111-1111-111111111111|ADMIN";

  @Mock private BillerCatalogRepository repository;
  @Mock private BillerAdapterFactory adapterFactory;
  @Mock private BillerCatalogService catalogService;
  @Mock private AuditLogService auditLogService;

  private BillerAdminService service;
  private final UUID billerId = UUID.randomUUID();
  private final Biller biller =
      new Biller(billerId, "ELECTROCO", "ElectroCo", "REST_JSON", BillerCategory.ELECTRICITY, true);

  @BeforeEach
  void setUp() {
    service =
        new BillerAdminService(
            repository,
            adapterFactory,
            catalogService,
            auditLogService,
            JsonMapper.builder().build(),
            new BigDecimal("5.00"),
            new BigDecimal("10000.00"));
  }

  private CreateServiceRequest serviceRequest(String min, String max) {
    return new CreateServiceRequest(
        "Electricity bill",
        AmountSource.INQUIRY,
        new BigDecimal(min),
        new BigDecimal(max),
        List.of(new InputFieldRequest("meter_number", "Meter number", "NUMBER", "^[0-9]{6,12}$")),
        "initial setup");
  }

  @Test
  void createBillerRejectsUnknownAdapter() {
    when(adapterFactory.isSupported("FAWRY")).thenReturn(false);

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () ->
            service.createBiller(
                new CreateBillerRequest(
                    "FAWRY", "Fawry", "REST_JSON", BillerCategory.WATER, "new biller"),
                ADMIN));

    verify(repository, never()).saveBiller(any());
  }

  @Test
  void createBillerRejectsDuplicateCode() {
    when(adapterFactory.isSupported("ELECTROCO")).thenReturn(true);
    when(repository.existsBillerByCode("ELECTROCO")).thenReturn(true);

    assertThrows(
        DomainExceptions.ConflictRequestException.class,
        () ->
            service.createBiller(
                new CreateBillerRequest(
                    "electroco", "ElectroCo", "REST_JSON", BillerCategory.ELECTRICITY, "again"),
                ADMIN));
  }

  @Test
  void createBillerSavesAndWritesOneAuditRecord() {
    when(adapterFactory.isSupported("ELECTROCO")).thenReturn(true);
    when(repository.existsBillerByCode("ELECTROCO")).thenReturn(false);
    when(repository.saveBiller(any(Biller.class))).thenAnswer(inv -> inv.getArgument(0));

    service.createBiller(
        new CreateBillerRequest(
            "ELECTROCO", "ElectroCo", "REST_JSON", BillerCategory.ELECTRICITY, "new biller"),
        ADMIN);

    verify(auditLogService)
        .record(
            eq(ADMIN),
            eq("CREATE_BILLER"),
            eq("BILLER"),
            any(UUID.class),
            isNull(),
            eq("CATALOG_CHANGE"),
            eq("new biller"),
            anyString());
  }

  @Test
  void createServiceRejectsMaximumAboveGlobalMaximum() {
    when(repository.findBillerById(billerId)).thenReturn(Optional.of(biller));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> service.createService(billerId, serviceRequest("5.00", "12000.00"), ADMIN));
  }

  @Test
  void createServiceRejectsMinimumBelowGlobalMinimum() {
    when(repository.findBillerById(billerId)).thenReturn(Optional.of(biller));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> service.createService(billerId, serviceRequest("3.00", "1000.00"), ADMIN));
  }

  @Test
  void createServiceRejectsMinimumAboveMaximum() {
    when(repository.findBillerById(billerId)).thenReturn(Optional.of(biller));

    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> service.createService(billerId, serviceRequest("500.00", "400.00"), ADMIN));
  }

  @Test
  void createServiceSavesFieldsAndAudits() {
    when(repository.findBillerById(billerId)).thenReturn(Optional.of(biller));
    when(repository.saveService(any(BillerService.class))).thenAnswer(inv -> inv.getArgument(0));

    service.createService(billerId, serviceRequest("5.00", "10000.00"), ADMIN);

    verify(repository).replaceFields(any(UUID.class), any());
    verify(auditLogService)
        .record(
            eq(ADMIN),
            eq("CREATE_SERVICE"),
            eq("BILLER_SERVICE"),
            any(UUID.class),
            isNull(),
            eq("CATALOG_CHANGE"),
            eq("initial setup"),
            anyString());
  }

  @Test
  void disablingAserviceWritesDisableAudit() {
    UUID serviceId = UUID.randomUUID();
    BillerService existing =
        new BillerService(
            serviceId,
            billerId,
            "Electricity bill",
            AmountSource.INQUIRY,
            new BigDecimal("5.00"),
            new BigDecimal("10000.00"),
            true);
    when(repository.findServiceById(serviceId)).thenReturn(Optional.of(existing));
    when(repository.findFieldsByServiceId(serviceId)).thenReturn(List.of());
    when(repository.saveService(any(BillerService.class))).thenAnswer(inv -> inv.getArgument(0));

    service.editService(
        serviceId,
        new EditServiceRequest(
            "Electricity bill",
            new BigDecimal("5.00"),
            new BigDecimal("10000.00"),
            false,
            List.of(
                new InputFieldRequest("meter_number", "Meter number", "NUMBER", "^[0-9]{6,12}$")),
            "maintenance"),
        ADMIN);

    verify(auditLogService)
        .record(
            eq(ADMIN),
            eq("DISABLE_SERVICE"),
            eq("BILLER_SERVICE"),
            eq(serviceId),
            isNull(),
            eq("CATALOG_CHANGE"),
            eq("maintenance"),
            anyString());
  }
}