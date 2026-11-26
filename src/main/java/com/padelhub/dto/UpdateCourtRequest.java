package com.padelhub.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * New name and price for a court. The type cannot change: an indoor court stays indoor.
 */
public record UpdateCourtRequest(
        @NotBlank @Size(max = 50) String name,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal basePricePerSlot) {
}
