package com.padelhub.dto;

import com.padelhub.model.CourtType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Data to build a new court. The type (INDOOR or OUTDOOR) decides which class is created.
 */
public record CreateCourtRequest(
        @NotBlank @Size(max = 50) String name,
        @NotNull CourtType type,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal basePricePerSlot) {
}
