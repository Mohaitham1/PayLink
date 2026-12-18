package com.paylink.reconciliation.infrastructure.persistence.repository;

import com.paylink.reconciliation.infrastructure.persistence.entity.ReconciliationDifferenceEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data JPA repository for {@link ReconciliationDifferenceEntity}. */
public interface ReconciliationDifferenceJpaRepository
    extends JpaRepository<ReconciliationDifferenceEntity, UUID> {

  @Query(
      "SELECT d FROM ReconciliationDifferenceEntity d "
          + "WHERE (:settlementFileId IS NULL OR d.settlementFileId = :settlementFileId) "
          + "AND (:reviewStatus IS NULL OR d.reviewStatus = :reviewStatus) "
          + "ORDER BY d.createdAt DESC")
  List<ReconciliationDifferenceEntity> findFiltered(
      @Param("settlementFileId") UUID settlementFileId,
      @Param("reviewStatus") String reviewStatus);
}
