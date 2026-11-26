package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * The member has already used every booking of their plan for that month (monthly_booking_quota) (409).
 */
public class QuotaExceededException extends PadelClubException {

    public QuotaExceededException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
