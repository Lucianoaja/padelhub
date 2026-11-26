package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * No reservation with that id, or it is not the kind of reservation the endpoint works with (404).
 */
public class ReservationNotFoundException extends PadelClubException {

    public ReservationNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
