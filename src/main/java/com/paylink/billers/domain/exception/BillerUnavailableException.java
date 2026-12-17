package com.paylink.billers.domain.exception;

import com.paylink.shared.exception.DomainExceptions;

/** The biller did not answer correctly. It is returned to the client as 503. */
public class BillerUnavailableException extends 
    DomainExceptions.ServiceUnavailableRequestException {

  public BillerUnavailableException(String message) {
    super("BILLER_UNAVAILABLE: " + message);
  }

  public BillerUnavailableException(String message, Throwable cause) {
    super("BILLER_UNAVAILABLE: " + message, cause);
  }
}