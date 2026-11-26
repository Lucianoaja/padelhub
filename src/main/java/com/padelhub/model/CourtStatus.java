package com.padelhub.model;

/**
 * Only AVAILABLE courts can be booked. CLOSED_WEATHER is used for outdoor courts (rain, wind).
 */
public enum CourtStatus {
    AVAILABLE,
    MAINTENANCE,
    CLOSED_WEATHER
}
