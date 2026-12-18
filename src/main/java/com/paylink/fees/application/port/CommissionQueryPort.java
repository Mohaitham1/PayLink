package com.paylink.fees.application.port;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.UUID;

/** Public Fees read port exposing credited commission totals for Reconciliation daily reporting. */
public interface CommissionQueryPort {

  /** Returns the sum of {@code CREDITED} commissions for the given {@code paymentIds}. */
  BigDecimal sumCreditedCommissionsForPayments(Collection<UUID> paymentIds);
}
