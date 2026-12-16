package com.paylink.fees.domain.repository;

import java.time.LocalDate;
import java.util.UUID;

/** Repository port for checking active biller promotions. */
public interface PromotionRepository {

  boolean hasActivePromotion(UUID billerId, LocalDate date);
}