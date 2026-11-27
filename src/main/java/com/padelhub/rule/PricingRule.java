package com.padelhub.rule;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Strategy for the price of a court slot at a given time of day.
 * PricingService asks every rule if it applies to the slot and lets that rule change the court's base price.
 * A new rule (for example weekend pricing) is a new class; PricingService does not change.
 */
public interface PricingRule {

    /** True if this rule prices a slot that starts at this time. */
    boolean appliesTo(LocalDateTime slotStart);

    /** The slot price after this rule, worked out from the court's base price. */
    BigDecimal apply(BigDecimal basePrice);
}
