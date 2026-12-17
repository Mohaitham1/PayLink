package com.paylink.billercatalog.application.service;

import com.paylink.billercatalog.api.dto.BillerCatalogDtos.BillerResponse;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.ServiceResponse;
import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.model.BillerService;
import com.paylink.billercatalog.domain.model.BillerServiceDetails;
import com.paylink.billercatalog.domain.model.RequiredInputField;
import com.paylink.billercatalog.domain.repository.BillerCatalogRepository;
import com.paylink.shared.exception.DomainExceptions;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Application service for reading the biller catalog. */
@Service
public class BillerCatalogService {

  private final BillerCatalogRepository repository;

  /** Creates the service. */
  public BillerCatalogService(BillerCatalogRepository repository) {
    this.repository = repository;
  }

  /**
   * Lists the billers a customer can pay: active billers with at least one active service.
   *
   * @return the billers with their active services and input fields
   */
  @Transactional(readOnly = true)
  public List<BillerResponse> listActiveBillers() {
    return repository.findAllBillers().stream()
        .filter(Biller::active)
        .sorted(Comparator.comparing(Biller::name))
        .map(biller -> toBillerResponse(biller, true))
        .filter(response -> !response.services().isEmpty())
        .toList();
  }

  /**
   * Lists every biller, including disabled ones (admin view).
   *
   * @return all billers with all their services
   */
  @Transactional(readOnly = true)
  public List<BillerResponse> listAllBillers() {
    return repository.findAllBillers().stream()
        .sorted(Comparator.comparing(Biller::name))
        .map(biller -> toBillerResponse(biller, false))
        .toList();
  }

  /**
   * Builds the response of one biller.
   *
   * @param biller the biller
   * @param activeOnly when true, disabled services are left out
   * @return the biller with its services
   */
  @Transactional(readOnly = true)
  public BillerResponse toBillerResponse(Biller biller, boolean activeOnly) {
    List<ServiceResponse> services =
        repository.findServicesByBillerId(biller.id()).stream()
            .filter(service -> !activeOnly || service.active())
            .map(
                service ->
                    ServiceResponse.from(service, repository.findFieldsByServiceId(service.id())))
            .toList();
    return BillerResponse.from(biller, services);
  }

  /**
   * Finds a biller by code (used by Biller Integration).
   *
   * @param code the biller code
   * @return the biller
   * @throws DomainExceptions.NotFoundRequestException if there is no such biller
   */
  @Transactional(readOnly = true)
  public Biller findBillerByCode(String code) {
    return repository
        .findBillerByCode(code.trim().toUpperCase(java.util.Locale.ROOT))
        .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("BILLER_NOT_FOUND"));
  }

  /**
   * Returns a service that can be used to start a new inquiry or payment.
   *
   * @param serviceId the service identifier
   * @return the service with its biller and input fields
   * @throws DomainExceptions.NotFoundRequestException if the service does not exist
   * @throws DomainExceptions.UnprocessableRequestException if the biller or service is disabled
   */
  @Transactional(readOnly = true)
  public BillerServiceDetails getPayableService(UUID serviceId) {
    BillerService service =
        repository
            .findServiceById(serviceId)
            .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("SERVICE_NOT_FOUND"));
    Biller biller =
        repository
            .findBillerById(service.billerId())
            .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("BILLER_NOT_FOUND"));

    if (!biller.active()) {
      throw new DomainExceptions.UnprocessableRequestException("BILLER_DISABLED");
    }
    if (!service.active()) {
      throw new DomainExceptions.UnprocessableRequestException("SERVICE_DISABLED");
    }
    return new BillerServiceDetails(biller, service, repository.findFieldsByServiceId(serviceId));
  }

  /**
   * Checks the customer's input values against the required fields of the service.
   *
   * @param details the service details
   * @param values the input values, keyed by field name
   * @throws DomainExceptions.BadRequestException with INVALID_INPUT and the field name
   */
  public void validateInputValues(BillerServiceDetails details, Map<String, String> values) {
    for (RequiredInputField field : details.inputFields()) {
      String value = values == null ? null : values.get(field.name());
      boolean missing = value == null || value.isBlank();
      boolean wrongFormat =
          !missing
              && field.validationPattern() != null
              && !Pattern.matches(field.validationPattern(), value);
      if (missing || wrongFormat) {
        throw new DomainExceptions.BadRequestException("INVALID_INPUT: " + field.name());
      }
    }
  }
  
  /**
   * Returns the biller code of a service, even if the biller or service is disabled. Biller
   * Integration uses it to choose the adapter of a payment that is already in progress.
   *
   * @param serviceId the service identifier
   * @return the biller code (also the adapter key)
   */
  @Transactional(readOnly = true)
  public String findBillerCodeByServiceId(UUID serviceId) {
    BillerService service =
        repository
            .findServiceById(serviceId)
            .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("SERVICE_NOT_FOUND"));
    return repository
        .findBillerById(service.billerId())
        .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("BILLER_NOT_FOUND"))
        .code();
  }
}