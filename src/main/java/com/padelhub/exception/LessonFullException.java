package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * Every place of the group clinic is taken (409).
 */
public class LessonFullException extends PadelClubException {

    public LessonFullException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
