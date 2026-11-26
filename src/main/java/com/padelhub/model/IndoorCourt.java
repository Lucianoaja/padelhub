package com.padelhub.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.math.BigDecimal;

/**
 * Covered court with lights. It always charges the full base price and is never closed for weather.
 */
@Entity
@DiscriminatorValue("INDOOR")
public class IndoorCourt extends Court {

    protected IndoorCourt() {
    }

    public IndoorCourt(String name, BigDecimal basePricePerSlot) {
        super(name, basePricePerSlot);
    }

    @Override
    public BigDecimal calculateBasePrice() {
        return getBasePricePerSlot();
    }

    @Override
    public CourtType getType() {
        return CourtType.INDOOR;
    }

    @Override
    public boolean isAffectedByWeather() {
        return false;
    }
}
