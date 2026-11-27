package com.padelhub.dto;

import com.padelhub.model.CoachPayout;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One coach payout: the period, the rule that was used and the amount.
 */
public record PayoutResponse(Long id, Long coachId, String coachName, LocalDate periodStart, LocalDate periodEnd,
                             String ruleUsed, BigDecimal amount, LocalDateTime createdAt) {

    public static PayoutResponse from(CoachPayout payout) {
        return new PayoutResponse(payout.getId(), payout.getCoach().getId(),
                payout.getCoach().getUser().getFullName(), payout.getPeriodStart(), payout.getPeriodEnd(),
                payout.getRuleUsed(), payout.getAmount(), payout.getCreatedAt());
    }
}
