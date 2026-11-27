package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * The user's role does not allow this action (403 Forbidden).
 */
public class UnauthorizedActionException extends PadelClubException {

    public UnauthorizedActionException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
