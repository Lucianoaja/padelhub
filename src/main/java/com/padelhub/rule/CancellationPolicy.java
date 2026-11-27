package com.padelhub.rule;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Strategy for what a player pays when they do not play: after cancelling, or when they do not show up.
 * The amount is the player's share of the reservation; the result is the fee, with 2 decimals.
 */
public interface CancellationPolicy {

    /** Fee for cancelling a share of this amount at cancelledAt, for a reservation that starts at start. */
    BigDecimal cancellationFee(BigDecimal amount, LocalDateTime start, LocalDateTime cancelledAt);

    /** Fee for a share of this amount when the player did not come. */
    BigDecimal noShowFee(BigDecimal amount);
}
