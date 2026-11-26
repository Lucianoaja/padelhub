package com.padelhub.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;

/**
 * A court and a start time. Used to hold a slot and to move a booking to a new slot.
 */
public record SlotRequest(
        @NotNull @Positive Long courtId,
        @NotNull @Future LocalDateTime startTime) {
}
