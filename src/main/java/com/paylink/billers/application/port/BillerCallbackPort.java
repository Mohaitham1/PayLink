package com.paylink.billers.application.port;

import java.util.UUID;

/** Public Biller Integration contract for callback idempotency and callback-event persistence. */
public interface BillerCallbackPort {
  /**
   * Inserts a RECEIVED event when new. For an existing biller/reference pair, compares the hash,
   * marks the stored event DUPLICATE or CONFLICT, and returns that status without inserting.
   */
  CallbackRegistration register(
      UUID billerId, UUID paymentId, String callbackReference, String payloadHash);

  void markStatus(UUID billerId, String callbackReference, String status);

  /**
   * Defines RegistrationStatus for the PayLink module.
   */
  enum RegistrationStatus {
    REGISTERED,
    DUPLICATE,
    CONFLICT
  }

  /**
   * Defines CallbackRegistration for the PayLink module.
   */
  record CallbackRegistration(RegistrationStatus status) {}
}
