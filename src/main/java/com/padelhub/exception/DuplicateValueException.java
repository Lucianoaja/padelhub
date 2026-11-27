package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * A value that must be unique is already used, e.g. a username or a court name (409).
 */
public class DuplicateValueException extends PadelClubException {

    public DuplicateValueException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
