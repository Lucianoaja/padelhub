package com.padelhub.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Book one court for one 90-minute slot, for example:
 * {"courtId": 1, "startTime": "2026-12-01T18:30", "playerMemberIds": [1, 2]}.
 * The price is split between the players in this order; the first player gets any remainder cent.
 */
public record BookingRequest(
        @NotNull @Positive Long courtId,
        @NotNull @Future LocalDateTime startTime,
        @NotNull @Size(min = 1, max = 4) List<@NotNull @Positive Long> playerMemberIds) {
}
