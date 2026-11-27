package com.padelhub.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * A coach with one or two players.
 */
@Entity
@DiscriminatorValue("PRIVATE_LESSON")
public class PrivateLesson extends Lesson {

    public static final int MAX_PLAYERS = 2;

    // One slot is 90 minutes = 1.5 hours of the coach's time
    private static final BigDecimal SLOT_HOURS = new BigDecimal("1.5");

    protected PrivateLesson() {
    }

    public PrivateLesson(Court court, LocalDateTime startTime, AppUser createdBy, Coach coach) {
        super(court, startTime, createdBy, MAX_PLAYERS, coach);
    }

    /** The coach's rate for 90 minutes. It costs the same with 1 or 2 students; they share it. */
    @Override
    public BigDecimal calculatePrice(int numberOfPlayers) {
        return getCoach().getHourlyRate().multiply(SLOT_HOURS).setScale(2, RoundingMode.HALF_UP);
    }

    /** A private lesson needs at least one student. */
    @Override
    public int getMinPlayers() {
        return 1;
    }

    @Override
    public String getDisplayName() {
        return "Private lesson";
    }
}
