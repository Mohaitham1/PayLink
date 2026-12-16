package com.paylink.fees.infrastructure.persistence.repository;

import com.paylink.fees.infrastructure.persistence.entity.PromotionEntity;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** JPA repository for biller promotions. */
public interface PromotionJpaRepository
    extends JpaRepository<PromotionEntity, UUID> {

  boolean existsByBillerIdAndActiveTrueAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
      UUID billerId, LocalDate date, LocalDate currentDate);
}