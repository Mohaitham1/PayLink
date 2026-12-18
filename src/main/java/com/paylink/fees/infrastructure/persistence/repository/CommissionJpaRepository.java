package com.paylink.fees.infrastructure.persistence.repository;

import com.paylink.fees.infrastructure.persistence.entity.CommissionEntity;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** JPA repository for agent commissions. */
public interface CommissionJpaRepository
    extends JpaRepository<CommissionEntity, UUID> {

  boolean existsByPaymentId(UUID paymentId);

  @Query(
      "SELECT COALESCE(SUM(c.amount), 0) FROM CommissionEntity c "
          + "WHERE c.status = 'CREDITED' AND c.paymentId IN :paymentIds")
  BigDecimal sumCreditedAmountByPaymentIds(@Param("paymentIds") Collection<UUID> paymentIds);
}