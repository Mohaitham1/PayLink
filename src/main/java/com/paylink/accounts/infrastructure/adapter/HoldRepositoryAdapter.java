
package com.paylink.accounts.infrastructure.adapter;

import com.paylink.accounts.domain.model.Hold;
import com.paylink.accounts.domain.repository.HoldRepository;
import com.paylink.accounts.infrastructure.persistence.entity.HoldEntity;
import com.paylink.accounts.infrastructure.persistence.repository.HoldJpaRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Adapter connecting the hold domain repository to JPA. */
@Repository
public class HoldRepositoryAdapter implements HoldRepository {

  private final HoldJpaRepository holdJpaRepository;

  public HoldRepositoryAdapter(HoldJpaRepository holdJpaRepository) {
    this.holdJpaRepository = holdJpaRepository;
  }

  @Override
  public Hold save(Hold hold) {
    HoldEntity entity =
        new HoldEntity(
            hold.id(),
            hold.walletId(),
            hold.paymentId(),
            hold.amount(),
            hold.status(),
            hold.createdAt(),
            hold.updatedAt());

    HoldEntity saved = holdJpaRepository.save(entity);
    return toDomain(saved);
  }

  @Override
  public Optional<Hold> findById(UUID holdId) {
    return holdJpaRepository.findById(holdId).map(this::toDomain);
  }

  @Override
  public Optional<Hold> findByPaymentId(UUID paymentId) {
    return holdJpaRepository.findByPaymentId(paymentId).map(this::toDomain);
  }

  private Hold toDomain(HoldEntity entity) {
    return new Hold(
        entity.getId(),
        entity.getWalletId(),
        entity.getPaymentId(),
        entity.getAmount(),
        entity.getStatus(),
        entity.getCreatedAt(),
        entity.getUpdatedAt());
  }
}
