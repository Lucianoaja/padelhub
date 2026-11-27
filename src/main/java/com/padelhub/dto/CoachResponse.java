package com.padelhub.dto;

import com.padelhub.model.Coach;

import java.math.BigDecimal;

/**
 * Public view of a coach. The login (username, email) is not shown because this list is public.
 */
public record CoachResponse(Long id, String fullName, String level, BigDecimal hourlyRate, boolean active) {

    public static CoachResponse from(Coach coach) {
        return new CoachResponse(coach.getId(), coach.getUser().getFullName(), coach.getLevel(),
                coach.getHourlyRate(), coach.getUser().isActive());
    }
}
