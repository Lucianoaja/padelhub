package com.padelhub.dto;

import com.padelhub.model.PaymentMethod;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Money received for an invoice, e.g. {"amount": 7.50, "method": "CARD"}. Euros with at most 2 decimals.
 */
public record PaymentRequest(
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal amount,
        @NotNull PaymentMethod method) {
}
