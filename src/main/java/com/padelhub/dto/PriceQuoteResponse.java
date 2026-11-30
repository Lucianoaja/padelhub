package com.padelhub.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * What one court slot would cost the member, step by step, before they book it:
 * courtPrice (indoor or outdoor) -> timePrice (after the peak or off-peak rule) -> totalPrice (after the plan
 * discount). Nothing is saved: booking the slot calculates the price again with the same PricingService.
 */
public record PriceQuoteResponse(Long courtId, String courtName, LocalDateTime startTime, BigDecimal courtPrice,
                                 BigDecimal timePrice, String planName, BigDecimal discountPercent,
                                 BigDecimal totalPrice) {
}
