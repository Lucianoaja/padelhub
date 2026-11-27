package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * No user with that id (404).
 */
public class UserNotFoundException extends PadelClubException {

    public UserNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
