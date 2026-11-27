package com.padelhub.rule;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Evenings are when most members want to play, so slots starting at 18:00 or later cost 25% more.
 * The start time decides: the 17:00 slot is off-peak, the 18:30, 20:00 and 21:30 slots are peak.
 */
@Component
public class PeakHourPricing implements PricingRule {

    public static final LocalTime PEAK_START = LocalTime.of(18, 0);

    private static final BigDecimal PEAK_FACTOR = new BigDecimal("1.25");

    @Override
    public boolean appliesTo(LocalDateTime slotStart) {
        return !slotStart.toLocalTime().isBefore(PEAK_START);
    }

    @Override
    public BigDecimal apply(BigDecimal basePrice) {
        return basePrice.multiply(PEAK_FACTOR).setScale(2, RoundingMode.HALF_UP);
    }
}
