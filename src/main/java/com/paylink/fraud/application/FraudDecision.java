package com.paylink.fraud.application;

/**
 * Defines FraudDecision for the PayLink module.
 */
public record FraudDecision(boolean approved, String reasonCode, String message) {
  public static FraudDecision approve() {
    return new FraudDecision(true, "APPROVED", "No fraud rules were triggered");
  }

  public static FraudDecision reject(String code, String message) {
    return new FraudDecision(false, code, message);
  }
}
