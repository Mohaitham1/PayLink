package com.paylink.fees.infrastructure.persistence.repository;

import com.paylink.fees.infrastructure.persistence.entity.FeeConfigEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** JPA repository for fee configurations. */
public interface FeeConfigJpaRepository extends JpaRepository<FeeConfigEntity, UUID> {

  Optional<FeeConfigEntity> findByBillerServiceIdAndActiveTrue(UUID billerServiceId);

  @Query(
      value = """
          SELECT bs.biller_id
          FROM dbo.BILLER_SERVICES bs
          WHERE bs.id = :billerServiceId
          """,
      nativeQuery = true)
  Optional<UUID> findBillerIdByBillerServiceId(
      @Param("billerServiceId") UUID billerServiceId);
}