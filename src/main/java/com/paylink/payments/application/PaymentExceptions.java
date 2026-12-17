package com.paylink.payments.application;

import com.paylink.shared.exception.ApplicationException;
import org.springframework.http.HttpStatus;

/** HTTP-status exceptions specific to payment processing. */
public final class PaymentExceptions {
  private PaymentExceptions() {}

  /**
   * Defines ServiceUnavailable for the PayLink module.
   */
  public static class ServiceUnavailable extends ApplicationException {
    public ServiceUnavailable(String message) {
      super(message, HttpStatus.SERVICE_UNAVAILABLE);
    }
  }

  /**
   * Defines UnprocessableEntity for the PayLink module.
   */
  public static class UnprocessableEntity extends ApplicationException {
    public UnprocessableEntity(String message) {
      super(message, HttpStatus.UNPROCESSABLE_ENTITY);
    }
  }

  /**
   * Defines UnauthorizedCallback for the PayLink module.
   */
  public static class UnauthorizedCallback extends ApplicationException {
    public UnauthorizedCallback(String message) {
      super(message, HttpStatus.UNAUTHORIZED);
    }
  }
}
