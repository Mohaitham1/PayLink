package com.paylink.reconciliation.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Public read port allowing Reconciliation to resolve biller metadata and service ids. */
public interface BillerQueryPort {

  /** Returns all billers (including disabled ones) with their service identifiers. */
  List<BillerInfo> listAllBillers();

  /** Resolves a single biller by id. */
  Optional<BillerInfo> findBillerById(UUID billerId);

  /** Resolves a single biller by its unique code (for example {@code ELECTROCO}). */
  Optional<BillerInfo> findBillerByCode(String billerCode);

  /** Immutable biller projection owned by Reconciliation's query contract. */
  record BillerInfo(
      UUID id, String code, String name, boolean active, List<UUID> serviceIds) {}
}
