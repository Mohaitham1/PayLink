package com.paylink.shared.exception;

import com.paylink.shared.api.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Translates exceptions into consistent JSON error responses. */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  /**
   * Handles application exceptions that carry their own HTTP status.
   *
   * @param exception the exception that was thrown
   * @param request the current request
   * @return the error response
   */
  @ExceptionHandler(ApplicationException.class)
  public ResponseEntity<ApiErrorResponse> handleApplicationException(
      ApplicationException exception, HttpServletRequest request) {
    HttpStatus status = exception.getStatus();

    return buildResponse(status, exception.getMessage(), request);
  }

  /**
   * Handles bean-validation failures in request bodies.
   *
   * @param exception the validation exception
   * @param request the current request
   * @return a bad-request response with field-level messages
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiErrorResponse> handleInvalidRequest(
      MethodArgumentNotValidException exception, HttpServletRequest request) {
    String message =
        exception.getBindingResult().getFieldErrors().stream()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .distinct()
            .collect(Collectors.joining("; "));

    return buildResponse(HttpStatus.BAD_REQUEST, message, request);
  }

  /**
   * Handles malformed JSON, invalid parameter types, and constraint violations.
   *
   * @param exception the request exception
   * @param request the current request
   * @return a bad-request response
   */
  @ExceptionHandler({
    HttpMessageNotReadableException.class,
    MethodArgumentTypeMismatchException.class,
    MissingServletRequestParameterException.class,
    ConstraintViolationException.class
  })
  public ResponseEntity<ApiErrorResponse> handleBadRequest(
      Exception exception, HttpServletRequest request) {
    return buildResponse(HttpStatus.BAD_REQUEST, "Invalid request", request);
  }

  /**
   * Handles requests for endpoints or resources that do not exist.
   *
   * @param exception the exception that was thrown
   * @param request the current request
   * @return the error response
   */
  @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
  public ResponseEntity<ApiErrorResponse> handleNotFoundException(
      Exception exception, HttpServletRequest request) {
    return buildResponse(HttpStatus.NOT_FOUND, "Endpoint not found", request);
  }

  /**
   * Handles requests that use an HTTP method the endpoint does not support.
   *
   * @param exception the exception that was thrown
   * @param request the current request
   * @return the error response, including the allowed methods
   */
  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<ApiErrorResponse> handleMethodNotAllowed(
      HttpRequestMethodNotSupportedException exception, HttpServletRequest request) {
    HttpStatus status = HttpStatus.METHOD_NOT_ALLOWED;

    ApiErrorResponse response =
        new ApiErrorResponse(
            Instant.now(),
            status.value(),
            status.getReasonPhrase(),
            "HTTP method not allowed for this endpoint",
            request.getRequestURI());

    return ResponseEntity.status(status).headers(exception.getHeaders()).body(response);
  }

  /**
   * Handles any unexpected exception without leaking internal details.
   *
   * @param exception the exception that was thrown
   * @param request the current request
   * @return the error response
   */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiErrorResponse> handleGeneralException(
      Exception exception, HttpServletRequest request) {
    log.error("Unexpected application error", exception);

    return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error", request);
  }

  private ResponseEntity<ApiErrorResponse> buildResponse(
      HttpStatus status, String message, HttpServletRequest request) {
    ApiErrorResponse response =
        new ApiErrorResponse(
            Instant.now(),
            status.value(),
            status.getReasonPhrase(),
            message,
            request.getRequestURI());

    return ResponseEntity.status(status).body(response);
  }
}
