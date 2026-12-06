package com.paylink.shared.exception;

import org.springframework.http.HttpStatus;

/** Base class for exceptions that map to an HTTP status. */
public class ApplicationException extends RuntimeException {

  private final HttpStatus status;

  public ApplicationException(String message, HttpStatus status, Throwable cause) {
    super(message, cause);
    this.status = status;
  }

  public ApplicationException(String message, HttpStatus status) {
    this(message, status, null);
  }

  public HttpStatus getStatus() {
    return status;
  }
}
