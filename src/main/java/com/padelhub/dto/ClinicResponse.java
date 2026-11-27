package com.padelhub.dto;

import com.padelhub.model.GroupClinic;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A group clinic that members can still join. It shows how many places are left but not who
 * the other players are, because anyone can read this list.
 */
public record ClinicResponse(Long id, String courtName, LocalDateTime startTime, LocalDateTime endTime,
                             String coachName, String coachLevel, BigDecimal pricePerPlace,
                             int placesTaken, int placesLeft) {

    public static ClinicResponse from(GroupClinic clinic) {
        int taken = clinic.getPlayers().size();
        return new ClinicResponse(clinic.getId(), clinic.getCourt().getName(), clinic.getStartTime(),
                clinic.getEndTime(), clinic.getCoach().getUser().getFullName(), clinic.getCoach().getLevel(),
                clinic.getPlacePrice(), taken, clinic.getMaxPlayers() - taken);
    }
}
