package com.padelhub.rule;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Free with 24 hours' notice, 50% later, 100% for a no-show.
 */
class StandardCancellationPolicyTest {

    private final CancellationPolicy policy = new StandardCancellationPolicy();

    private final LocalDateTime start = LocalDate.now().plusDays(3).atTime(18, 30);
    private final BigDecimal share = new BigDecimal("7.50");

    @Test
    void cancellationFee_twoDaysBefore_isFree() {
        BigDecimal fee = policy.cancellationFee(share, start, start.minusDays(2));

        assertThat(fee).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void cancellationFee_oneMinuteLessThanTwentyFourHoursBefore_costsHalfTheShare() {
        BigDecimal fee = policy.cancellationFee(share, start, start.minusHours(24).plusMinutes(1));

        assertThat(fee).isEqualTo(new BigDecimal("3.75"));
    }
}
