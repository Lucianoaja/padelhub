package com.padelhub.rule;

import com.padelhub.exception.InvalidRuleException;
import com.padelhub.model.Lesson;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;

/**
 * The coach earns a fixed fee for every hour they teach, whatever the lesson brought in.
 * A 90-minute lesson at 20.00 per hour earns 30.00.
 */
public class HourlyFeeCommission implements CommissionRule {

    private static final BigDecimal MINUTES_PER_HOUR = new BigDecimal("60");

    private final BigDecimal feePerHour;

    public HourlyFeeCommission(BigDecimal feePerHour) {
        if (feePerHour.signum() < 0) {
            throw new InvalidRuleException("An hourly fee cannot be negative: " + feePerHour.toPlainString());
        }
        this.feePerHour = feePerHour;
    }

    @Override
    public BigDecimal calculate(Lesson lesson) {
        long minutes = Duration.between(lesson.getStartTime(), lesson.getEndTime()).toMinutes();
        BigDecimal hours = BigDecimal.valueOf(minutes).divide(MINUTES_PER_HOUR, 2, RoundingMode.HALF_UP);
        return feePerHour.multiply(hours).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public String describe() {
        return feePerHour.setScale(2, RoundingMode.HALF_UP).toPlainString() + " per hour taught";
    }
}
