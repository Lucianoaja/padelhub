package com.padelhub.rule;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Slots before the peak hours are charged the court's normal base price.
 * It uses the same start hour as PeakHourPricing, so every slot gets exactly one of the two rules.
 */
@Component
public class OffPeakPricing implements PricingRule {

    @Override
    public boolean appliesTo(LocalDateTime slotStart) {
        return slotStart.toLocalTime().isBefore(PeakHourPricing.PEAK_START);
    }

    @Override
    public BigDecimal apply(BigDecimal basePrice) {
        return basePrice.setScale(2, RoundingMode.HALF_UP);
    }
}
