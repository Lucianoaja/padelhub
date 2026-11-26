package com.padelhub.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.time.LocalDateTime;

/**
 * Members renting a court to play among themselves (padel is played 2 vs 2, so up to 4 players).
 */
@Entity
@DiscriminatorValue("COURT_BOOKING")
public class CourtBooking extends Reservation {

    public static final int MAX_PLAYERS = 4;

    protected CourtBooking() {
    }

    public CourtBooking(Court court, LocalDateTime startTime, AppUser createdBy) {
        super(court, startTime, createdBy, MAX_PLAYERS);
    }

    @Override
    public String getDisplayName() {
        return "Court booking";
    }
}
