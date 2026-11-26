package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * The member asked for a date further ahead than their plan allows (advance_booking_days) (400).
 */
public class BookingWindowException extends PadelClubException {

    public BookingWindowException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
