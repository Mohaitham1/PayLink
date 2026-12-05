
package com.paylink.shared.exception;

import org.springframework.http.HttpStatus;

public final class DomainExceptions {

    private DomainExceptions() {}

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
}
