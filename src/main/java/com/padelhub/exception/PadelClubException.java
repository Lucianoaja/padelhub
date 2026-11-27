package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * Parent of all our business exceptions. Each subclass decides which HTTP status the client gets,
 * so GlobalExceptionHandler needs only one method for all of them.
 * It extends RuntimeException so the services don't need "throws" on every method.
 */
public abstract class PadelClubException extends RuntimeException {

    private final HttpStatus status;

    protected PadelClubException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
