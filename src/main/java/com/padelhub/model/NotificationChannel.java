package com.padelhub.model;

/**
 * IN_APP is saved in the database and shown to the member. EMAIL_MOCK only writes a log line (no real email).
 */
public enum NotificationChannel {
    IN_APP,
    EMAIL_MOCK
}
