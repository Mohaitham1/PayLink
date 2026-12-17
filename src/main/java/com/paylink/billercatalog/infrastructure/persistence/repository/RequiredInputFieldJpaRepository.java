package com.paylink.billercatalog.infrastructure.persistence.repository;

import com.paylink.billercatalog.infrastructure.persistence.entity.RequiredInputFieldEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data repository for required input fields. */
public interface RequiredInputFieldJpaRepository
    extends JpaRepository<RequiredInputFieldEntity, UUID> {

  List<RequiredInputFieldEntity> findByBillerServiceId(UUID billerServiceId);

  /** Deletes immediately, so the same names can be inserted again in the same transaction. */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("DELETE FROM RequiredInputFieldEntity f WHERE f.billerServiceId = :serviceId")
  void deleteByServiceId(@Param("serviceId") UUID serviceId);
}