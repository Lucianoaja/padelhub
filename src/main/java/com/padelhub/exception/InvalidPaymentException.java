package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * The payment cannot be recorded: it is more than what is still owed on the invoice,
 * or the invoice does not have to be paid (a refund, or the charge of a cancelled reservation) (400).
 */
public class InvalidPaymentException extends PadelClubException {

    public InvalidPaymentException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
