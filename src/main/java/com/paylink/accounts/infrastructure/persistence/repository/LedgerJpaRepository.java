
package com.paylink.accounts.infrastructure.persistence.repository;

import com.paylink.accounts.infrastructure.persistence.entity.LedgerEntryEntity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data repository for ledger entries. */
public interface LedgerJpaRepository extends JpaRepository<LedgerEntryEntity, UUID> {

  @Query(
      value =
          """
          SELECT COALESCE(SUM(amount), 0)
          FROM LEDGER_ENTRIES
          WHERE wallet_id = :walletId
            AND bucket = :bucket
          """,
      nativeQuery = true)
  BigDecimal sumAmountByWalletIdAndBucket(
      @Param("walletId") UUID walletId, @Param("bucket") String bucket);

  List<LedgerEntryEntity> findTop50ByWalletIdOrderByCreatedAtDesc(UUID walletId);

  Optional<LedgerEntryEntity> findByHoldIdAndEntryTypeAndBucket(
      UUID holdId, String entryType, String bucket);

  boolean existsByOriginalEntryIdAndEntryType(UUID originalEntryId, String entryType);
}
