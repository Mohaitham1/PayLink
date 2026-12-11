package com.paylink.fees.infrastructure.adapter;

import com.paylink.fees.domain.model.Commission;
import com.paylink.fees.domain.repository.CommissionRepository;
import com.paylink.fees.infrastructure.persistence.entity.CommissionEntity;
import com.paylink.fees.infrastructure.persistence.repository.CommissionJpaRepository;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Adapter for commission repository operations. */
@Repository
public class CommissionRepositoryAdapter implements CommissionRepository {

  private final CommissionJpaRepository commissionJpaRepository;

  public CommissionRepositoryAdapter(CommissionJpaRepository commissionJpaRepository) {
    this.commissionJpaRepository = commissionJpaRepository;
  }

  @Override
  public boolean existsByPaymentId(UUID paymentId) {
    return commissionJpaRepository.existsByPaymentId(paymentId);
  }

  @Override
  public void save(Commission commission) {
    commissionJpaRepository.save(
        new CommissionEntity(
            commission.id(),
            commission.paymentId(),
            commission.agentId(),
            commission.amount(),
            commission.status(),
            commission.createdAt()));
  }
}