package com.padelhub.dto;

import com.padelhub.model.SlotStatus;

import java.time.LocalDateTime;

/**
 * One line of a court's timetable. heldUntil is only filled in when the status is HELD,
 * so other users know when to try again. Who holds it is not shown, for privacy.
 */
public record SlotResponse(LocalDateTime startTime, LocalDateTime endTime, SlotStatus status,
                           LocalDateTime heldUntil) {
}
