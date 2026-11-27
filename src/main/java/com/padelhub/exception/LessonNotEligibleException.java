package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * There is nothing to pay the coach for: only COMPLETED and fully paid lessons count for a payout (409).
 */
public class LessonNotEligibleException extends PadelClubException {

    public LessonNotEligibleException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
