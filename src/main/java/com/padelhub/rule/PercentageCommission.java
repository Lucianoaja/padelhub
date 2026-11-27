package com.padelhub.rule;

import com.padelhub.exception.InvalidRuleException;
import com.padelhub.model.Lesson;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The coach earns a percentage of what the lesson brought in, e.g. 60% of 45.00 = 27.00.
 * Busy clinics pay the coach more than a lesson with one student.
 */
public class PercentageCommission implements CommissionRule {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final BigDecimal percent;

    public PercentageCommission(BigDecimal percent) {
        if (percent.signum() < 0 || percent.compareTo(HUNDRED) > 0) {
            throw new InvalidRuleException("A percentage commission must be between 0 and 100, not "
                    + percent.toPlainString());
        }
        this.percent = percent;
    }

    @Override
    public BigDecimal calculate(Lesson lesson) {
        return lesson.getTotalPrice().multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    @Override
    public String describe() {
        // stripTrailingZeros turns 60.00 into 60, so the text reads "60% of lesson revenue"
        return percent.stripTrailingZeros().toPlainString() + "% of lesson revenue";
    }
}
