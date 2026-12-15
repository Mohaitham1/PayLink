package com.paylink.fees.infrastructure.adapter;

import com.paylink.fees.domain.repository.PromotionRepository;
import com.paylink.fees.infrastructure.persistence.repository.PromotionJpaRepository;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Adapter for promotion repository operations. */
@Repository
public class PromotionRepositoryAdapter implements PromotionRepository {

  private final PromotionJpaRepository promotionJpaRepository;

  public PromotionRepositoryAdapter(PromotionJpaRepository promotionJpaRepository) {
    this.promotionJpaRepository = promotionJpaRepository;
  }

  @Override
  public boolean hasActivePromotion(UUID billerId, LocalDate date) {
    return promotionJpaRepository
        .existsByBillerIdAndActiveTrueAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            billerId, date, date);
  }
}