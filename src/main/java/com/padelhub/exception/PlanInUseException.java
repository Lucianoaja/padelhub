package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * A plan cannot be deleted while members still use it (409).
 */
public class PlanInUseException extends PadelClubException {

    public PlanInUseException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
