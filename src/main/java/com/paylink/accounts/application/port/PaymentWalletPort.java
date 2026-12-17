package com.paylink.accounts.application.port;

import java.util.UUID;

/** Public Accounts contract used by Payment Processing to validate wallet ownership. */
public interface PaymentWalletPort {
  /**
   * Validates wallet ownership and active state, then returns BASIC or VERIFIED for a customer.
   * Implementations return VERIFIED for agents because their daily payment limit is the verified
   * limit.
   */
  String verifyOwnerAndGetVerificationLevel(UUID walletId, UUID ownerId, String ownerType);
}
