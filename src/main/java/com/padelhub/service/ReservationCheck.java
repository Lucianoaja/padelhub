package com.padelhub.service;

import com.padelhub.exception.InvalidBookingException;
import com.padelhub.model.Reservation;
import com.padelhub.model.ReservationStatus;

import java.time.LocalDateTime;

/**
 * Checks on the state of a reservation that several services need, kept in one place like RoleCheck.
 * Package-private because only the services use it.
 */
final class ReservationCheck {

    private ReservationCheck() {
    }

    /**
     * Throws 400 unless the reservation is still CONFIRMED and has not started yet.
     * Only then can it be moved or joined. action is the verb for the message, e.g. "moved".
     */
    static void requireUpcoming(Reservation reservation, String action) {
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new InvalidBookingException("Reservation " + reservation.getId() + " is "
                    + reservation.getStatus() + ". Only confirmed reservations can be " + action);
        }
        if (!reservation.getStartTime().isAfter(LocalDateTime.now())) {
            throw new InvalidBookingException("Reservation " + reservation.getId()
                    + " has already started and can no longer be " + action);
        }
    }
}
