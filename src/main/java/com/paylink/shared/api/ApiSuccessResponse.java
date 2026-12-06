package com.paylink.shared.api;

/**
 * Standard success body returned by the API.
 *
 * @param message a human readable description of the result
 * @param status the HTTP status code
 * @param data the response payload
 * @param extra optional extra information
 * @param <T> the type of the payload
 */
public record ApiSuccessResponse<T>(String message, int status, T data, Object extra) {}
