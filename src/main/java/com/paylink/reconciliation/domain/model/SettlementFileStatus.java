package com.paylink.reconciliation.domain.model;

/** Processing lifecycle status of a {@code SETTLEMENT_FILES} record. */
public enum SettlementFileStatus {
  RECEIVED,
  PROCESSING,
  COMPLETED,
  FAILED
}
