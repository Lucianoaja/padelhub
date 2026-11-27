package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * No membership plan with that id (404).
 */
public class PlanNotFoundException extends PadelClubException {

    public PlanNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
