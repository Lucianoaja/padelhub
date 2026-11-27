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
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * What the club pays a coach for the lessons in one period, and which commission rule was used.
 */
@Entity
@Table(name = "coach_payout")
public class CoachPayout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "coach_id", nullable = false)
    private Coach coach;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    // For example "60% of lesson revenue" or "30.00 per hour"
    @Column(name = "rule_used", nullable = false, length = 100)
    private String ruleUsed;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected CoachPayout() {
    }

    public CoachPayout(Coach coach, LocalDate periodStart, LocalDate periodEnd,
                       BigDecimal amount, String ruleUsed, LocalDateTime createdAt) {
        this.coach = coach;
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.amount = amount.setScale(2, RoundingMode.HALF_UP);
        this.ruleUsed = ruleUsed;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Coach getCoach() {
        return coach;
    }

    public LocalDate getPeriodStart() {
        return periodStart;
    }

    public LocalDate getPeriodEnd() {
        return periodEnd;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getRuleUsed() {
        return ruleUsed;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
