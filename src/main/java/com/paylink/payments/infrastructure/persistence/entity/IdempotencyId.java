package com.paylink.payments.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * Defines IdempotencyId for the PayLink module.
 */
@Embeddable
public class IdempotencyId implements Serializable {
  @Column(name = "owner_type", length = 20)
  private String ownerType;

  @Column(name = "owner_id")
  private UUID ownerId;

  @Column(name = "idempotency_key", length = 255)
  private String idempotencyKey;

  protected IdempotencyId() {}

  /**
   * Executes the IdempotencyId operation.
   */
  public IdempotencyId(String type, UUID owner, String key) {
    ownerType = type;
    ownerId = owner;
    idempotencyKey = key;
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) {
      return true;
    }
    if (!(other instanceof IdempotencyId that)) {
      return false;
    }
    return Objects.equals(ownerType, that.ownerType)
        && Objects.equals(ownerId, that.ownerId)
        && Objects.equals(idempotencyKey, that.idempotencyKey);
  }

  @Override
  public int hashCode() {
    return Objects.hash(ownerType, ownerId, idempotencyKey);
  }
}
