package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * The booking or lesson request breaks a rule that is not about time,
 * e.g. the same player twice or moving a cancelled booking (400).
 */
public class InvalidBookingException extends PadelClubException {

    public InvalidBookingException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
