package com.padelhub.dto;

import com.padelhub.model.CommissionType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A payout for one coach and period, e.g. {"coachId": 1, "periodStart": "2026-11-01", "periodEnd": "2026-11-30",
 * "ruleType": "PERCENTAGE", "rate": 60}. rate is a percentage (0-100) or a fee per hour, depending on ruleType.
 * The range of the rate is checked by the rule itself (InvalidRuleException), so every rule object is valid.
 */
public record PayoutRequest(
        @NotNull @Positive Long coachId,
        @NotNull LocalDate periodStart,
        @NotNull LocalDate periodEnd,
        @NotNull CommissionType ruleType,
        @NotNull @Digits(integer = 8, fraction = 2) BigDecimal rate) {
}
