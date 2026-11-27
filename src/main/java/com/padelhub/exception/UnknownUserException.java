package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * The X-Username header names a user that does not exist or was deactivated (401 Unauthorized).
 */
public class UnknownUserException extends PadelClubException {

    public UnknownUserException(String username) {
        super(HttpStatus.UNAUTHORIZED, "No active user called '" + username
                + "'. Send a valid username in the X-Username header, for example: reception");
    }
}
