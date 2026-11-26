package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * Another user is holding this slot for a few minutes while they finish their booking (409).
 */
public class SlotHeldException extends PadelClubException {

    public SlotHeldException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
