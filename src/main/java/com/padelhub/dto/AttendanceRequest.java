package com.padelhub.dto;

import com.padelhub.model.ReservationStatus;
import jakarta.validation.constraints.NotNull;

/**
 * What happened: COMPLETED (the reservation took place) or NO_SHOW (the players did not come).
 */
public record AttendanceRequest(@NotNull ReservationStatus status) {
}
