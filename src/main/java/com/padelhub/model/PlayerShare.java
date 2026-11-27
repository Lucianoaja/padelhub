package com.padelhub.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * One player inside one reservation and their part of the price.
 * This is the join table between member and reservation (many-to-many), with extra columns for the money.
 */
@Entity
@Table(name = "reservation_player")
public class PlayerShare {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "share_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal shareAmount;

    @Column(name = "amount_paid", nullable = false, precision = 10, scale = 2)
    private BigDecimal amountPaid;

    protected PlayerShare() {
    }

    public PlayerShare(Member member, BigDecimal shareAmount) {
        this.member = member;
        this.shareAmount = shareAmount.setScale(2, RoundingMode.HALF_UP);
        this.amountPaid = new BigDecimal("0.00");
    }

    public BigDecimal getAmountDue() {
        return shareAmount.subtract(amountPaid);
    }

    public boolean isFullyPaid() {
        return amountPaid.compareTo(shareAmount) >= 0;
    }

    public Long getId() {
        return id;
    }

    public Reservation getReservation() {
        return reservation;
    }

    // Package-private: only Reservation.addPlayer() sets this, so both sides of the relation stay in sync
    void setReservation(Reservation reservation) {
        this.reservation = reservation;
    }

    public Member getMember() {
        return member;
    }

    public BigDecimal getShareAmount() {
        return shareAmount;
    }

    public void setShareAmount(BigDecimal shareAmount) {
        this.shareAmount = shareAmount.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getAmountPaid() {
        return amountPaid;
    }

    public void setAmountPaid(BigDecimal amountPaid) {
        this.amountPaid = amountPaid.setScale(2, RoundingMode.HALF_UP);
    }
}
