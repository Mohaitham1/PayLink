package com.paylink.shared.exception;

import org.springframework.http.HttpStatus;

/** Holder for the common exceptions that are mapped to HTTP error responses. */
public final class DomainExceptions {

  private DomainExceptions() {}

  /** Exception that results in a 400 Bad Request response. */
  public static class BadRequestException extends ApplicationException {
    public BadRequestException(String message, Throwable cause) {
      super(message, HttpStatus.BAD_REQUEST, cause);
    }

    public BadRequestException(String message) {
      this(message, null);
    }

    public BadRequestException() {
      this("BadRequest");
    }
  }

  /** Exception that results in a 409 Conflict response. */
  public static class ConflictRequestException extends ApplicationException {
    public ConflictRequestException(String message, Throwable cause) {
      super(message, HttpStatus.CONFLICT, cause);
    }

    public ConflictRequestException(String message) {
      this(message, null);
    }

    public ConflictRequestException() {
      this("ConflictRequest");
    }
  }

  /** Exception that results in a 404 Not Found response. */
  public static class NotFoundRequestException extends ApplicationException {
    public NotFoundRequestException(String message, Throwable cause) {
      super(message, HttpStatus.NOT_FOUND, cause);
    }

    public NotFoundRequestException(String message) {
      this(message, null);
    }

    public NotFoundRequestException() {
      this("NotFoundRequest");
    }
  }

  /** Exception that results in a 401 Unauthorized response. */
  public static class UnauthorizedRequestException extends ApplicationException {
    public UnauthorizedRequestException(String message, Throwable cause) {
      super(message, HttpStatus.UNAUTHORIZED, cause);
    }

    public UnauthorizedRequestException(String message) {
      this(message, null);
    }

    public UnauthorizedRequestException() {
      this("UnauthorizedRequest");
    }
  }

  /** Exception that results in a 403 Forbidden response. */
  public static class ForbiddenRequestException extends ApplicationException {
    public ForbiddenRequestException(String message, Throwable cause) {
      super(message, HttpStatus.FORBIDDEN, cause);
    }

    public ForbiddenRequestException(String message) {
      this(message, null);
    }

    public ForbiddenRequestException() {
      this("ForbiddenRequest");
    }
  }

  /** Exception that results in a 429 Too Many Requests response. */
  public static class TooManyRequestException extends ApplicationException {
    public TooManyRequestException(String message, Throwable cause) {
      super(message, HttpStatus.TOO_MANY_REQUESTS, cause);
    }

    public TooManyRequestException(String message) {
      this(message, null);
    }

    public TooManyRequestException() {
      this("TooManyRequest");
    }
  }

  /** Exception that results in a 422 Unprocessable Entity response. */
  public static class UnprocessableRequestException extends ApplicationException {
    @SuppressWarnings("deprecation")
    public UnprocessableRequestException(String message, Throwable cause) {
      super(message, HttpStatus.UNPROCESSABLE_ENTITY, cause);
    }

    public UnprocessableRequestException(String message) {
      this(message, null);
    }
  }

  /** Exception that results in a 503 Service Unavailable response. */
  public static class ServiceUnavailableRequestException extends ApplicationException {
    public ServiceUnavailableRequestException(String message, Throwable cause) {
      super(message, HttpStatus.SERVICE_UNAVAILABLE, cause);
    }

    public ServiceUnavailableRequestException(String message) {
      this(message, null);
    }
  }
}
