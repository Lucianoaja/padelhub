package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * The coach already teaches another lesson at that time, maybe on another court (409).
 */
public class CoachUnavailableException extends PadelClubException {

    public CoachUnavailableException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
