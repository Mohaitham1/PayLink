package com.paylink.billers.domain.port;

import com.paylink.billers.domain.model.BillerContracts.BillInquiryRequest;
import com.paylink.billers.domain.model.BillerContracts.BillInquiryResult;
import com.paylink.billers.domain.model.BillerContracts.BillerCallback;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentResult;
import com.paylink.shared.exception.DomainExceptions;
import java.util.Map;

/** Port that hides the protocol of one biller. The rest of the system uses only this. */
public interface BillerAdapter {

  /** Returns the biller code in the catalog (also the key used by the factory). */
  String billerCode();

  /** Asks the biller what the customer owes. Billers without inquiry keep this default. */
  default BillInquiryResult inquire(BillInquiryRequest request) {
    throw new DomainExceptions.BadRequestException("INQUIRY_NOT_SUPPORTED");
  }

  /** Sends a payment. Never throws for biller problems: it returns an outcome. */
  BillerPaymentResult pay(BillerPaymentRequest request);

  /** Asks the biller about a payment it may have received (used for Unknown payments). */
  BillerPaymentResult queryStatus(String reference);

  /** Parses an asynchronous callback. Only billers with callbacks override this. */
  default BillerCallback parseCallback(String rawBody) {
    throw new DomainExceptions.BadRequestException("CALLBACK_NOT_SUPPORTED");
  }

  /** Returns a required input value or fails with 400 INVALID_INPUT. */
  default String requireInput(Map<String, String> values, String name) {
    String value = values == null ? null : values.get(name);
    if (value == null || value.isBlank()) {
      throw new DomainExceptions.BadRequestException("INVALID_INPUT: " + name);
    }
    return value;
  }
}