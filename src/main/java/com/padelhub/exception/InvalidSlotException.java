package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * The start time is not a real slot: slots last 90 minutes from 08:00 to 23:00, and must be in the future (400).
 */
public class InvalidSlotException extends PadelClubException {

    public InvalidSlotException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
