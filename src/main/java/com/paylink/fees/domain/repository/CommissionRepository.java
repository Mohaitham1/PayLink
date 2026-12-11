package com.paylink.fees.domain.repository;

import com.paylink.fees.domain.model.Commission;
import java.util.UUID;

/** Repository port for agent commissions. */
public interface CommissionRepository {

  boolean existsByPaymentId(UUID paymentId);

  void save(Commission commission);
}