package com.padelhub.rule;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * The club's cancellation rules:
 * - cancelling 24 hours or more before the start is free (the club can still sell the slot),
 * - cancelling later costs 50% of the player's share,
 * - not showing up costs 100%.
 */
@Component
public class StandardCancellationPolicy implements CancellationPolicy {

    public static final int FREE_NOTICE_HOURS = 24;

    private static final BigDecimal LATE_FEE_FACTOR = new BigDecimal("0.50");
    private static final BigDecimal NO_SHOW_FEE_FACTOR = new BigDecimal("1.00");

    @Override
    public BigDecimal cancellationFee(BigDecimal amount, LocalDateTime start, LocalDateTime cancelledAt) {
        LocalDateTime lastFreeMoment = start.minusHours(FREE_NOTICE_HOURS);
        if (!cancelledAt.isAfter(lastFreeMoment)) {
            return new BigDecimal("0.00");
        }
        return amount.multiply(LATE_FEE_FACTOR).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal noShowFee(BigDecimal amount) {
        return amount.multiply(NO_SHOW_FEE_FACTOR).setScale(2, RoundingMode.HALF_UP);
    }
}
