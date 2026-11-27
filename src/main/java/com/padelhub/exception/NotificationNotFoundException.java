package com.padelhub.exception;

import org.springframework.http.HttpStatus;

/**
 * No notification with that id (404).
 */
public class NotificationNotFoundException extends PadelClubException {

    public NotificationNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
