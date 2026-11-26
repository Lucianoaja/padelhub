package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * The new status makes no sense for this court, e.g. closing an indoor court for weather (400).
 */
public class InvalidCourtStatusException extends PadelClubException {

    public InvalidCourtStatusException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
