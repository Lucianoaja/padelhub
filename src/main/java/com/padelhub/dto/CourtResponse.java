package com.padelhub.dto;

import com.padelhub.model.Court;
import com.padelhub.model.CourtStatus;
import com.padelhub.model.CourtType;

import java.math.BigDecimal;

/**
 * slotPrice is what one 90-minute slot costs on this court before peak hours and plan discounts.
 */
public record CourtResponse(Long id, String name, CourtType type, BigDecimal basePricePerSlot,
                            BigDecimal slotPrice, CourtStatus status, boolean bookable) {

    public static CourtResponse from(Court court) {
        return new CourtResponse(court.getId(), court.getName(), court.getType(), court.getBasePricePerSlot(),
                court.calculateBasePrice(), court.getStatus(), court.isBookable());
    }
}
