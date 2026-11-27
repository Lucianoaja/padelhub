package com.padelhub.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Data to create or change a membership plan. The discount is a percentage between 0 and 100.
 * Money and percentages have at most 2 decimals.
 */
public record PlanRequest(
        @NotBlank @Size(max = 50) String name,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal monthlyFee,
        @NotNull @Positive Integer monthlyBookingQuota,
        @NotNull @Positive Integer advanceBookingDays,
        @NotNull @PositiveOrZero @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal discountPercent) {
}
