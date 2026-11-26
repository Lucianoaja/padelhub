package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * No court with that id (404).
 */
public class CourtNotFoundException extends PadelClubException {

    public CourtNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
