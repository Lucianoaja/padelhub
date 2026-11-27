package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * A rule was given a value that makes no sense, e.g. a negative fee or a commission above 100% (400).
 */
public class InvalidRuleException extends PadelClubException {

    public InvalidRuleException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
