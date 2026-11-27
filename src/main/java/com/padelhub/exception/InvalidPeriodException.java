package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * A period that cannot exist, e.g. one that ends before it starts (400).
 */
public class InvalidPeriodException extends PadelClubException {

    public InvalidPeriodException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
