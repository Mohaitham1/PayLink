package com.paylink.shared.api;

public record ApiSuccessResponse<T>(
        String message,
        int status,
        T data,
        Object extra
) {}