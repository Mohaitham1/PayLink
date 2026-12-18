package com.paylink.reconciliation.domain.model;

/** Categories of discrepancies detected during settlement reconciliation. */
public enum DifferenceType {
  AMOUNT_MISMATCH,
  STATUS_MISMATCH,
  MISSING_AT_BILLER,
  MISSING_AT_PAYLINK,
  MISSING_SETTLEMENT_FILE
}
