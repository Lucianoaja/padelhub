package com.padelhub.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One use of a court during one 90-minute slot.
 * Abstract because it is always a CourtBooking, a PrivateLesson or a GroupClinic.
 * All of them share the "reservation" table; res_type says which kind each row is.
 */
@Entity
@Table(name = "reservation")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "res_type")
public abstract class Reservation {

    public static final int SLOT_MINUTES = 90;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "court_id", nullable = false)
    private Court court;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @Column(name = "total_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalPrice;

    @ManyToOne(optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private AppUser createdBy;

    @Column(name = "max_players", nullable = false)
    private int maxPlayers;

    // The players and what each one has to pay. Saving the reservation also saves its players (cascade).
    @OneToMany(mappedBy = "reservation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PlayerShare> players = new ArrayList<>();

    protected Reservation() {
    }

    protected Reservation(Court court, LocalDateTime startTime, AppUser createdBy, int maxPlayers) {
        this.court = court;
        this.startTime = startTime;
        this.endTime = startTime.plusMinutes(SLOT_MINUTES);
        this.createdBy = createdBy;
        this.maxPlayers = maxPlayers;
        this.status = ReservationStatus.CONFIRMED;
        this.totalPrice = new BigDecimal("0.00");
    }

    /**
     * Name shown to users, e.g. in reminders: "Court booking", "Private lesson"...
     */
    public abstract String getDisplayName();

    /** Adds a player and links the share back to this reservation, so both sides of the relation agree. */
    public void addPlayer(PlayerShare share) {
        share.setReservation(this);
        players.add(share);
    }

    public boolean isFull() {
        return players.size() >= maxPlayers;
    }

    /** True if this user plays in the reservation (through their member profile). */
    public boolean hasPlayer(AppUser user) {
        for (PlayerShare share : players) {
            if (share.getMember().getUser().isSameUserAs(user)) {
                return true;
            }
        }
        return false;
    }

    /** The share of this member, for example to record that they paid it. */
    public PlayerShare getShareOf(Member member) {
        for (PlayerShare share : players) {
            if (share.getMember().getUser().isSameUserAs(member.getUser())) {
                return share;
            }
        }
        throw new IllegalArgumentException("Member " + member.getMemberCode() + " does not play in reservation " + id);
    }

    /** True when every player has paid their whole share. */
    public boolean isFullyPaid() {
        for (PlayerShare share : players) {
            if (!share.isFullyPaid()) {
                return false;
            }
        }
        return true;
    }

    /**
     * True while the players owe the full price. After a cancellation or a no-show they owe
     * a fee instead, so their CHARGE invoices stop counting (see Invoice.isPayable).
     */
    public boolean isChargedInFull() {
        return status == ReservationStatus.CONFIRMED || status == ReservationStatus.COMPLETED;
    }

    /** A cancelled reservation no longer blocks the court. */
    public boolean isActive() {
        return status != ReservationStatus.CANCELLED;
    }

    /**
     * True if this reservation and the time range [otherStart, otherEnd) share at least one minute.
     * A slot that starts exactly when this one ends does not overlap.
     */
    public boolean overlaps(LocalDateTime otherStart, LocalDateTime otherEnd) {
        return startTime.isBefore(otherEnd) && otherStart.isBefore(endTime);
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

    /** Rescheduling: puts the reservation on another court and/or time. It always keeps the 90-minute length. */
    public void moveTo(Court newCourt, LocalDateTime newStartTime) {
        this.court = newCourt;
        this.startTime = newStartTime;
        this.endTime = newStartTime.plusMinutes(SLOT_MINUTES);
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public void setStatus(ReservationStatus status) {
        this.status = status;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(BigDecimal totalPrice) {
        this.totalPrice = totalPrice.setScale(2, RoundingMode.HALF_UP);
    }

    public AppUser getCreatedBy() {
        return createdBy;
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    /** Read-only view: players must be added with addPlayer() so the link back is always set. */
    public List<PlayerShare> getPlayers() {
        return Collections.unmodifiableList(players);
    }
}
