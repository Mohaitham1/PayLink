package com.paylink.billercatalog.application.port;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Public Biller Catalog contract used by Payment Processing; the catalog owns the query. */
public interface BillerCatalogPort {
  /**
   * Returns the service whether active or disabled. Throws the shared not-found exception only
   * when the service id does not exist; payment processing applies the active-state rule.
   */
  BillerServiceDetails getService(UUID serviceId);

  /** Returns the owning biller's display name for {@code serviceId}, when available. */
  default Optional<String> findBillerNameByServiceId(UUID serviceId) {
    return Optional.empty();
  }

  /**
   * Defines BillerServiceDetails for the PayLink module.
   */
  record BillerServiceDetails(
      UUID id,
      UUID billerId,
      String name,
      BigDecimal minAmount,
      BigDecimal maxAmount,
      boolean active,
      Map<String, String> requiredInputs) {}
}
