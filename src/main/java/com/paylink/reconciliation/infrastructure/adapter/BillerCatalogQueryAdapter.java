package com.paylink.reconciliation.infrastructure.adapter;

import com.paylink.billercatalog.api.dto.BillerCatalogDtos.BillerResponse;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.ServiceResponse;
import com.paylink.billercatalog.application.service.BillerCatalogService;
import com.paylink.reconciliation.application.port.BillerQueryPort;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Adapter implementing {@link BillerQueryPort} via {@link BillerCatalogService}. */
@Component
public class BillerCatalogQueryAdapter implements BillerQueryPort {

  private final BillerCatalogService catalogService;

  /** Creates the adapter. */
  public BillerCatalogQueryAdapter(BillerCatalogService catalogService) {
    this.catalogService =
        Objects.requireNonNull(catalogService, "catalogService must not be null");
  }

  @Override
  public List<BillerInfo> listAllBillers() {
    return catalogService.listAllBillers().stream().map(BillerCatalogQueryAdapter::toInfo).toList();
  }

  @Override
  public Optional<BillerInfo> findBillerById(UUID billerId) {
    if (billerId == null) {
      return Optional.empty();
    }
    return listAllBillers().stream().filter(b -> billerId.equals(b.id())).findFirst();
  }

  @Override
  public Optional<BillerInfo> findBillerByCode(String billerCode) {
    if (billerCode == null || billerCode.isBlank()) {
      return Optional.empty();
    }
    String normalized = billerCode.trim().toUpperCase(Locale.ROOT);
    return listAllBillers().stream()
        .filter(b -> normalized.equals(b.code().toUpperCase(Locale.ROOT)))
        .findFirst();
  }

  private static BillerInfo toInfo(BillerResponse biller) {
    List<UUID> serviceIds = biller.services().stream().map(ServiceResponse::serviceId).toList();
    return new BillerInfo(
        biller.billerId(), biller.code(), biller.name(), biller.active(), serviceIds);
  }
}
