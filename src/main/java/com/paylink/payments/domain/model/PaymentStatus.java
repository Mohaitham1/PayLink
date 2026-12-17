package com.paylink.payments.domain.model;

/** Supported payment lifecycle states. */
public enum PaymentStatus {
  INITIATED, FUNDS_HELD, SENT_TO_BILLER, COMPLETED, FAILED, UNKNOWN, REJECTED, REFUNDED;

  /**
   * Executes the databaseValue operation.
   */
  public String databaseValue() {
    return switch (this) {
      case INITIATED -> "Initiated";
      case FUNDS_HELD -> "FundsHeld";
      case SENT_TO_BILLER -> "SentToBiller";
      case COMPLETED -> "Completed";
      case FAILED -> "Failed";
      case UNKNOWN -> "Unknown";
      case REJECTED -> "Rejected";
      case REFUNDED -> "Refunded";
    };
  }

  public static PaymentStatus fromDatabaseValue(String value) {
    return PaymentStatus.valueOf(value.replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase());
  }

  /**
   * Executes the canTransitionTo operation.
   */
  public boolean canTransitionTo(PaymentStatus next) {
    return switch (this) {
      case INITIATED -> next == FUNDS_HELD || next == REJECTED;
      case FUNDS_HELD -> next == SENT_TO_BILLER;
      case SENT_TO_BILLER -> next == COMPLETED || next == FAILED || next == UNKNOWN;
      case UNKNOWN -> next == COMPLETED || next == FAILED;
      case COMPLETED -> false;
      case FAILED -> next == REFUNDED;
      case REJECTED, REFUNDED -> false;
    };
  }
}
