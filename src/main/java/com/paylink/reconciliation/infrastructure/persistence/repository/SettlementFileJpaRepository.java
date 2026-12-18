package com.paylink.reconciliation.infrastructure.persistence.repository;

import com.paylink.reconciliation.infrastructure.persistence.entity.SettlementFileEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data JPA repository for {@link SettlementFileEntity}. */
public interface SettlementFileJpaRepository extends JpaRepository<SettlementFileEntity, UUID> {

  Optional<SettlementFileEntity> findByBillerIdAndBusinessDateAndContentHash(
      UUID billerId, LocalDate businessDate, String contentHash);

  @Query(
      "SELECT f FROM SettlementFileEntity f "
          + "WHERE (:businessDate IS NULL OR f.businessDate = :businessDate) "
          + "AND (:billerId IS NULL OR f.billerId = :billerId) "
          + "AND (:status IS NULL OR f.status = :status) "
          + "ORDER BY f.businessDate DESC, f.createdAt DESC")
  List<SettlementFileEntity> findFiltered(
      @Param("businessDate") LocalDate businessDate,
      @Param("billerId") UUID billerId,
      @Param("status") String status);
}
