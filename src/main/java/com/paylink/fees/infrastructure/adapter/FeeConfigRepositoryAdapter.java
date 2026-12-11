package com.paylink.fees.infrastructure.adapter;

import com.paylink.fees.domain.model.FeeConfig;
import com.paylink.fees.domain.repository.FeeConfigRepository;
import com.paylink.fees.infrastructure.persistence.entity.FeeConfigEntity;
import com.paylink.fees.infrastructure.persistence.repository.FeeConfigJpaRepository;
import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Adapter for fee configuration repository operations. */
@Repository
public class FeeConfigRepositoryAdapter implements FeeConfigRepository {

  private final FeeConfigJpaRepository feeConfigJpaRepository;

  public FeeConfigRepositoryAdapter(FeeConfigJpaRepository feeConfigJpaRepository) {
    this.feeConfigJpaRepository = feeConfigJpaRepository;
  }

  @Override
  public Optional<FeeConfig> findActiveByBillerServiceId(UUID billerServiceId) {
    return feeConfigJpaRepository
        .findByBillerServiceIdAndActiveTrue(billerServiceId)
        .map(this::toDomain);
  }

  @Override
  public Optional<UUID> findBillerIdByBillerServiceId(UUID billerServiceId) {
    return feeConfigJpaRepository.findBillerIdByBillerServiceId(billerServiceId);
  }

  private FeeConfig toDomain(FeeConfigEntity entity) {
    return new FeeConfig(
        entity.getId(),
        entity.getBillerServiceId(),
        entity.getStrategyType(),
        toMoney(entity.getFixedAmount()),
        entity.getPercentageRate(),
        toMoney(entity.getMinimumFee()),
        toMoney(entity.getThresholdAmount()),
        toMoney(entity.getLowerTierFee()),
        toMoney(entity.getUpperTierFee()),
        entity.isActive());
  }

  private Money toMoney(BigDecimal amount) {
    return amount == null ? null : Money.of(amount);
  }
}