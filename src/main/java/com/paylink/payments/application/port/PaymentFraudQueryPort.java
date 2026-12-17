package com.paylink.payments.application.port;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Read-only payment facts exposed to the Fraud module without sharing payment entities. */
public interface PaymentFraudQueryPort {
  BigDecimal sumBillAmountSince(String accountType, UUID accountId, Instant since);

  long countPaymentRequestsSince(String accountType, UUID accountId, Instant since);
}
