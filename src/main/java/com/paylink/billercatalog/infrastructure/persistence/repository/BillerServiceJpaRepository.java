package com.paylink.billercatalog.infrastructure.persistence.repository;

import com.paylink.billercatalog.infrastructure.persistence.entity.BillerServiceEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for biller services. */
public interface BillerServiceJpaRepository extends JpaRepository<BillerServiceEntity, UUID> {

  List<BillerServiceEntity> findByBillerId(UUID billerId);
}