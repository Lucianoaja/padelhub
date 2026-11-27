package com.padelhub.model;

import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A reservation run by a coach. Abstract because it is either a PrivateLesson or a GroupClinic.
 * The coach_id column stays empty for court bookings.
 */
@Entity
public abstract class Lesson extends Reservation {

    @ManyToOne
    @JoinColumn(name = "coach_id")
    private Coach coach;

    protected Lesson() {
    }

    protected Lesson(Court court, LocalDateTime startTime, AppUser createdBy, int maxPlayers, Coach coach) {
        super(court, startTime, createdBy, maxPlayers);
        this.coach = coach;
    }

    /**
     * Total price of the lesson for this many players, worked out from the coach's hourly rate.
     * Each kind of lesson calculates it in its own way (polymorphism), like Court.calculateBasePrice().
     */
    public abstract BigDecimal calculatePrice(int numberOfPlayers);

    /** The fewest players the lesson can be created with. */
    public abstract int getMinPlayers();

    /** A coach may only see and manage the lessons they teach. */
    public boolean isTaughtBy(AppUser user) {
        return coach != null && coach.getUser().isSameUserAs(user);
    }

    public Coach getCoach() {
        return coach;
    }

    public void setCoach(Coach coach) {
        this.coach = coach;
    }
}
