package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * No coach with that id, or the user has no coach profile (404).
 */
public class CoachNotFoundException extends PadelClubException {

    public CoachNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
