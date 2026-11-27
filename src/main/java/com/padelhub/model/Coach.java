package com.padelhub.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Club profile of a coach. The login is in the linked AppUser.
 */
@Entity
@Table(name = "coach")
public class Coach {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Like Member: the cascade saves the login together with the coach, so registering a coach is one save
    @OneToOne(optional = false, cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private AppUser user;

    // Free text such as "Beginner", "Intermediate" or "Advanced"
    @Column(nullable = false, length = 30)
    private String level;

    @Column(name = "hourly_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal hourlyRate;

    protected Coach() {
    }

    public Coach(AppUser user, String level, BigDecimal hourlyRate) {
        this.user = user;
        this.level = level;
        this.hourlyRate = hourlyRate.setScale(2, RoundingMode.HALF_UP);
    }

    public Long getId() {
        return id;
    }

    public AppUser getUser() {
        return user;
    }

    public String getLevel() {
        return level;
    }

    public void setLevel(String level) {
        this.level = level;
    }

    public BigDecimal getHourlyRate() {
        return hourlyRate;
    }

    public void setHourlyRate(BigDecimal hourlyRate) {
        this.hourlyRate = hourlyRate.setScale(2, RoundingMode.HALF_UP);
    }
}
