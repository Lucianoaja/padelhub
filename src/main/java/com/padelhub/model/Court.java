package com.padelhub.model;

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
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A padel court. It is abstract because every real court is either indoor or outdoor.
 * SINGLE_TABLE keeps both kinds in one "court" table; the court_type column says which one a row is.
 */
@Entity
@Table(name = "court")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "court_type")
public abstract class Court {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    @Column(name = "base_price_per_slot", nullable = false, precision = 10, scale = 2)
    private BigDecimal basePricePerSlot;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CourtStatus status;

    protected Court() {
    }

    protected Court(String name, BigDecimal basePricePerSlot) {
        this.name = name;
        this.basePricePerSlot = basePricePerSlot.setScale(2, RoundingMode.HALF_UP);
        this.status = CourtStatus.AVAILABLE;
    }

    /**
     * Price of one 90-minute slot before peak hours and plan discounts.
     * Each kind of court calculates it in its own way (polymorphism).
     */
    public abstract BigDecimal calculateBasePrice();

    public abstract CourtType getType();

    /** Only courts without a roof can be closed because of rain or wind. */
    public abstract boolean isAffectedByWeather();

    public boolean isBookable() {
        return status == CourtStatus.AVAILABLE;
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

    public BigDecimal getBasePricePerSlot() {
        return basePricePerSlot;
    }

    public void setBasePricePerSlot(BigDecimal basePricePerSlot) {
        this.basePricePerSlot = basePricePerSlot.setScale(2, RoundingMode.HALF_UP);
    }

    public CourtStatus getStatus() {
        return status;
    }

    public void setStatus(CourtStatus status) {
        this.status = status;
    }
}
