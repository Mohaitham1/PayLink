
package com.paylink.accounts.infrastructure.persistence.repository;

import com.paylink.accounts.infrastructure.persistence.entity.WalletEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data repository for wallets. */
public interface WalletJpaRepository extends JpaRepository<WalletEntity, UUID> {

  Optional<WalletEntity> findByCustomerId(UUID customerId);

  Optional<WalletEntity> findByAgentId(UUID agentId);

  boolean existsByIdAndCustomerId(UUID walletId, UUID customerId);

  boolean existsByIdAndAgentId(UUID walletId, UUID agentId);

  @Query(
      "SELECT c.verificationLevel FROM WalletEntity w "
          + "JOIN CustomerEntity c ON c.id = w.customerId "
          + "WHERE w.id = :walletId")
  Optional<String> findCustomerVerificationLevelByWalletId(
      @Param("walletId") UUID walletId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      value =
          "SELECT * FROM dbo.WALLETS WITH (UPDLOCK, ROWLOCK) WHERE id = :walletId",
      nativeQuery = true)
  Optional<WalletEntity> findByIdForUpdate(@Param("walletId") UUID walletId);
}
