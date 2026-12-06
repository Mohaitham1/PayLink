package com.paylink.accounts.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

/** JPA entity that maps a row of the ledger entries table. */
@Entity
@Table(name = "LEDGER_ENTRIES", schema = "dbo")
public class LedgerEntryEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "wallet_id", nullable = false)
  private UUID walletId;

  @Column(name = "bucket", nullable = false, length = 20)
  private String bucket;

  @Column(name = "amount", nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  protected LedgerEntryEntity() {}
}
