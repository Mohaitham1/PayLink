package com.paylink.billercatalog.infrastructure.adapter;

import com.paylink.billercatalog.application.port.BillerCatalogPort;
import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.model.BillerService;
import com.paylink.billercatalog.domain.repository.BillerCatalogRepository;
import com.paylink.shared.exception.DomainExceptions;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Implements the catalog contract used by Payment Processing. */
@Component
public class BillerCatalogPortAdapter implements BillerCatalogPort {

  private final BillerCatalogRepository repository;

  public BillerCatalogPortAdapter(BillerCatalogRepository repository) {
    this.repository = repository;
  }

  /**
   * Returns the service whether it is active or disabled. The service counts as active only when
   * both the service and its biller are active.
   */
  @Override
  @Transactional(readOnly = true)
  public BillerServiceDetails getService(UUID serviceId) {
    BillerService service =
        repository
            .findServiceById(serviceId)
            .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("SERVICE_NOT_FOUND"));
    Biller biller =
        repository
            .findBillerById(service.billerId())
            .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("BILLER_NOT_FOUND"));

    // LinkedHashMap, not Map.of: a field without a pattern has a null value.
    Map<String, String> requiredInputs = new LinkedHashMap<>();
    repository
        .findFieldsByServiceId(serviceId)
        .forEach(field -> requiredInputs.put(field.name(), field.validationPattern()));

    return new BillerServiceDetails(
        service.id(),
        service.billerId(),
        service.name(),
        service.minAmount(),
        service.maxAmount(),
        biller.active() && service.active(),
        requiredInputs);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<String> findBillerNameByServiceId(UUID serviceId) {
    if (serviceId == null) {
      return Optional.empty();
    }
    return repository
        .findServiceById(serviceId)
        .flatMap(service -> repository.findBillerById(service.billerId()))
        .map(Biller::name);
  }
}