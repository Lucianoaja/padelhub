package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * No invoice with that id (404).
 */
public class InvoiceNotFoundException extends PadelClubException {

    public InvoiceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
