package com.padelhub.dto;

import com.padelhub.model.SlotHold;

import java.time.LocalDateTime;

/**
 * A slot kept for one user until expiresAt. Book it with POST /api/bookings before then.
 */
public record SlotHoldResponse(Long id, Long courtId, String courtName, LocalDateTime startTime,
                               String heldBy, LocalDateTime expiresAt) {

    public static SlotHoldResponse from(SlotHold hold) {
        return new SlotHoldResponse(hold.getId(), hold.getCourt().getId(), hold.getCourt().getName(),
                hold.getStartTime(), hold.getHeldBy().getUsername(), hold.getExpiresAt());
    }
}
