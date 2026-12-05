package com.paylink.accounts.infrastructure.persistence.entity;

import com.paylink.accounts.domain.model.WalletType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** JPA entity that maps a row of the wallets table. */
@Entity
@Table(name = "WALLETS")
public class WalletEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Enumerated(EnumType.STRING)
  @Column(name = "wallet_type", nullable = false, length = 30)
  private WalletType walletType;

  @Column(name = "customer_id")
  private UUID customerId;

  @Column(name = "agent_id")
  private UUID agentId;

  @Column(name = "biller_id")
  private UUID billerId;

  protected WalletEntity() {}

  /**
   * Creates a wallet entity.
   *
   * @param id the wallet identifier
   * @param walletType the type of the wallet
   * @param customerId the owning customer, if any
   * @param agentId the owning agent, if any
   * @param billerId the owning biller, if any
   */
  public WalletEntity(
      UUID id, WalletType walletType, UUID customerId, UUID agentId, UUID billerId) {
    this.id = id;
    this.walletType = walletType;
    this.customerId = customerId;
    this.agentId = agentId;
    this.billerId = billerId;
  }

  public UUID getId() {
    return id;
  }

  public WalletType getWalletType() {
    return walletType;
  }

  public UUID getCustomerId() {
    return customerId;
  }

  public UUID getAgentId() {
    return agentId;
  }

  public UUID getBillerId() {
    return billerId;
  }
}
