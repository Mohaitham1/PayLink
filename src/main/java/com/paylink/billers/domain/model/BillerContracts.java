package com.paylink.billers.domain.model;

import com.paylink.shared.util.Money;
import java.util.Map;

/** Provider-neutral request and result types shared by every biller adapter. */
public final class BillerContracts {

  /** Default PayLink reason code when a biller refuses without a known reason. */
  public static final String BILLER_REFUSED = "BILLER_REFUSED";

  private BillerContracts() {}

  /** What happened to a payment call, already translated from the biller's own answer. */
  public enum PaymentOutcome {
    CONFIRMED,
    REFUSED,
    ACCEPTED_PENDING,
    TIMED_OUT,
    NOT_FOUND
  }

  /** Bill inquiry request. The keys of inputValues are the catalog input field names. */
  public record BillInquiryRequest(Map<String, String> inputValues) {}

  /** Amount the customer owes, as reported by the biller. */
  public record BillInquiryResult(Money amountDue) {}

  /** Payment request. The reference is the PayLink payment reference, sent unchanged. */
  public record BillerPaymentRequest(
      String reference, Money amount, Map<String, String> inputValues) {}

  /** Result of a payment call or a status query. */
  public record BillerPaymentResult(
      PaymentOutcome outcome, String billerReference, String reasonCode) {

    /** The biller confirmed the payment. */
    public static BillerPaymentResult confirmed(String billerReference) {
      return new BillerPaymentResult(PaymentOutcome.CONFIRMED, billerReference, null);
    }

    /** The biller explicitly refused the payment. */
    public static BillerPaymentResult refused(String reasonCode) {
      return new BillerPaymentResult(PaymentOutcome.REFUSED, null, reasonCode);
    }

    /** The biller accepted the payment and will confirm later (callback). */
    public static BillerPaymentResult acceptedPending(String billerReference) {
      return new BillerPaymentResult(PaymentOutcome.ACCEPTED_PENDING, billerReference, null);
    }

    /** No safe answer was received: the payment must become Unknown. */
    public static BillerPaymentResult timedOut() {
      return new BillerPaymentResult(PaymentOutcome.TIMED_OUT, null, null);
    }

    /** The biller has no record of this payment. */
    public static BillerPaymentResult notFound() {
      return new BillerPaymentResult(PaymentOutcome.NOT_FOUND, null, null);
    }
  }

  /** Parsed asynchronous callback from a biller. */
  public record BillerCallback(String paylinkReference, boolean success, String reasonCode) {}
}