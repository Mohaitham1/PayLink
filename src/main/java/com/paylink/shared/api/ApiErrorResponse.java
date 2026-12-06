package com.paylink.shared.api;

import java.time.Instant;

/**
 * Standard error body returned by the API.
 *
 * @param timestamp the time the error occurred
 * @param status the HTTP status code
 * @param error the HTTP status reason phrase
 * @param message a human readable description of the error
 * @param path the request path that caused the error
 */
public record ApiErrorResponse(
    Instant timestamp, int status, String error, String message, String path) {}
