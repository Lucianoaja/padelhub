package com.padelhub.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Column;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/**
 * A short lock on a slot while a user finishes their booking.
 * The unique (court_id, start_time) constraint means the database itself refuses two holds on the same slot.
 */
@Entity
@Table(name = "slot_hold",
        uniqueConstraints = @UniqueConstraint(columnNames = {"court_id", "start_time"}))
public class SlotHold {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "court_id", nullable = false)
    private Court court;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @ManyToOne(optional = false)
    @JoinColumn(name = "held_by", nullable = false)
    private AppUser heldBy;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    protected SlotHold() {
    }

    public SlotHold(Court court, LocalDateTime startTime, AppUser heldBy, LocalDateTime expiresAt) {
        this.court = court;
        this.startTime = startTime;
        this.heldBy = heldBy;
        this.expiresAt = expiresAt;
    }

    /** At the exact expiry moment the hold is already over. */
    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }

    public boolean isHeldBy(AppUser user) {
        return heldBy.isSameUserAs(user);
    }

    public Long getId() {
        return id;
    }

    public Court getCourt() {
        return court;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public AppUser getHeldBy() {
        return heldBy;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }
}
