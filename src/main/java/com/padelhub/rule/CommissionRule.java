package com.padelhub.rule;

import com.padelhub.model.Lesson;

import java.math.BigDecimal;

/**
 * Strategy for what the club pays a coach for one lesson.
 * The manager picks the rule and its rate for every payout, so these objects are created per payout
 * and check their own rate when they are created.
 */
public interface CommissionRule {

    /** What the coach earns for this lesson, with 2 decimals. */
    BigDecimal calculate(Lesson lesson);

    /** Short text saved with the payout, e.g. "60% of lesson revenue". */
    String describe();
}
