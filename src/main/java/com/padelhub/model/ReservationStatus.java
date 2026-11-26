package com.padelhub.model;

/**
 * Life cycle of a reservation. Only CANCELLED frees the court again.
 */
public enum ReservationStatus {
    CONFIRMED,
    COMPLETED,
    CANCELLED,
    NO_SHOW
}
