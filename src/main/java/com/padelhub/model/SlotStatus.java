package com.padelhub.model;

/**
 * What a 90-minute slot looks like on the court timetable. It is calculated, not stored.
 * HELD slots are shown to everyone (read-only) so nobody thinks they are free; only the holder can book them.
 */
public enum SlotStatus {
    FREE,
    HELD,
    BOOKED,
    // the court is not bookable (maintenance, weather) or the slot has already started
    CLOSED
}
