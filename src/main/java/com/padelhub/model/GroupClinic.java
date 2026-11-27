package com.padelhub.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * A coach training a small group. Members join one by one until it is full (4 players).
 */
@Entity
@DiscriminatorValue("GROUP_CLINIC")
public class GroupClinic extends Lesson {

    public static final int MAX_PLAYERS = 4;

    // Each place costs 80% of the coach's hourly rate: cheaper for the player, and a full clinic pays well
    private static final BigDecimal PLACE_FACTOR = new BigDecimal("0.80");

    protected GroupClinic() {
    }

    public GroupClinic(Court court, LocalDateTime startTime, AppUser createdBy, Coach coach) {
        super(court, startTime, createdBy, MAX_PLAYERS, coach);
    }

    public BigDecimal getPlacePrice() {
        return getCoach().getHourlyRate().multiply(PLACE_FACTOR).setScale(2, RoundingMode.HALF_UP);
    }

    /** Every place has the same price, so the total grows as members join. */
    @Override
    public BigDecimal calculatePrice(int numberOfPlayers) {
        return getPlacePrice().multiply(BigDecimal.valueOf(numberOfPlayers));
    }

    /** A clinic can be published empty: members join it later. */
    @Override
    public int getMinPlayers() {
        return 0;
    }

    @Override
    public String getDisplayName() {
        return "Group clinic";
    }
}
