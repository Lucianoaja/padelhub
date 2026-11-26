package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * The court cannot be used at that time: it is closed, or another active reservation overlaps (409).
 */
public class CourtUnavailableException extends PadelClubException {

    public CourtUnavailableException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
