package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * The role change or new user role is not allowed, e.g. turning a member into a manager (400).
 */
public class InvalidRoleException extends PadelClubException {

    public InvalidRoleException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
