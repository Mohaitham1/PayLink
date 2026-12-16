package com.paylink.fees.domain.repository;

import com.paylink.fees.domain.model.FeeConfig;
import java.util.Optional;
import java.util.UUID;

/** Repository port for fee configurations. */
public interface FeeConfigRepository {

  Optional<FeeConfig> findActiveByBillerServiceId(UUID billerServiceId);

  Optional<UUID> findBillerIdByBillerServiceId(UUID billerServiceId);
}