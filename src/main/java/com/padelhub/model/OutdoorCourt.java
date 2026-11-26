package com.padelhub.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Open-air court. It is 20% cheaper because players are exposed to sun, wind and cold,
 * and it can be closed when the weather is bad.
 */
@Entity
@DiscriminatorValue("OUTDOOR")
public class OutdoorCourt extends Court {

    private static final BigDecimal OUTDOOR_FACTOR = new BigDecimal("0.80");

    protected OutdoorCourt() {
    }

    public OutdoorCourt(String name, BigDecimal basePricePerSlot) {
        super(name, basePricePerSlot);
    }

    @Override
    public BigDecimal calculateBasePrice() {
        return getBasePricePerSlot().multiply(OUTDOOR_FACTOR).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public CourtType getType() {
        return CourtType.OUTDOOR;
    }

    @Override
    public boolean isAffectedByWeather() {
        return true;
    }
}
