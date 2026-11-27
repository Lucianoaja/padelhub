package com.padelhub.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A plan a member pays every month (Basic, Standard, Premium).
 * It decides how many bookings they get, how far ahead they can book, and their discount.
 */
@Entity
@Table(name = "membership_plan")
public class MembershipPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    @Column(name = "monthly_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal monthlyFee;

    @Column(name = "monthly_booking_quota", nullable = false)
    private int monthlyBookingQuota;

    @Column(name = "advance_booking_days", nullable = false)
    private int advanceBookingDays;

    // 10.00 means 10% off
    @Column(name = "discount_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPercent;

    protected MembershipPlan() {
    }

    public MembershipPlan(String name, BigDecimal monthlyFee, int monthlyBookingQuota,
                          int advanceBookingDays, BigDecimal discountPercent) {
        this.name = name;
        this.monthlyFee = monthlyFee.setScale(2, RoundingMode.HALF_UP);
        this.monthlyBookingQuota = monthlyBookingQuota;
        this.advanceBookingDays = advanceBookingDays;
        this.discountPercent = discountPercent.setScale(2, RoundingMode.HALF_UP);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getMonthlyFee() {
        return monthlyFee;
    }

    public void setMonthlyFee(BigDecimal monthlyFee) {
        this.monthlyFee = monthlyFee.setScale(2, RoundingMode.HALF_UP);
    }

    public int getMonthlyBookingQuota() {
        return monthlyBookingQuota;
    }

    public void setMonthlyBookingQuota(int monthlyBookingQuota) {
        this.monthlyBookingQuota = monthlyBookingQuota;
    }

    public int getAdvanceBookingDays() {
        return advanceBookingDays;
    }

    public void setAdvanceBookingDays(int advanceBookingDays) {
        this.advanceBookingDays = advanceBookingDays;
    }

    public BigDecimal getDiscountPercent() {
        return discountPercent;
    }

    public void setDiscountPercent(BigDecimal discountPercent) {
        this.discountPercent = discountPercent.setScale(2, RoundingMode.HALF_UP);
    }
}
