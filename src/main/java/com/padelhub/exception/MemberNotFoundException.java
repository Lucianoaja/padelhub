package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * No member with that id, or the user has no member profile (404).
 */
public class MemberNotFoundException extends PadelClubException {

    public MemberNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
