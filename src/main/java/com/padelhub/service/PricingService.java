package com.padelhub.service;

import com.padelhub.model.Court;
import com.padelhub.model.Member;
import com.padelhub.model.MembershipPlan;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.Reservation;
import com.padelhub.rule.PricingRule;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Money maths for reservations: the price of a court slot and how a price is shared between players.
 * Court bookings and lessons both use it, so the "shares must add up to the total" rule lives in one place.
 */
@Service
public class PricingService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    // Spring passes every PricingRule bean (PeakHourPricing and OffPeakPricing)
    private final List<PricingRule> pricingRules;

    public PricingService(List<PricingRule> pricingRules) {
        this.pricingRules = pricingRules;
    }

    /**
     * Price of one court slot: the court's base price (outdoor courts are cheaper), then the pricing rule
     * for that time of day (peak hours cost 25% more), then the discount of the plan of the member who books.
     */
    public BigDecimal calculateCourtPrice(Court court, LocalDateTime start, MembershipPlan plan) {
        BigDecimal price = calculateTimePrice(court, start);
        BigDecimal discount = price.multiply(plan.getDiscountPercent()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        return price.subtract(discount);
    }

    /** The first two steps only: the court's base price after the rule for that time of day, before discounts. */
    public BigDecimal calculateTimePrice(Court court, LocalDateTime start) {
        return findRule(start).apply(court.calculateBasePrice());
    }

    /** Sets the reservation's total price and adds each player with their share of it, in the order given. */
    public void sharePrice(Reservation reservation, BigDecimal total, List<Member> players) {
        reservation.setTotalPrice(total);
        List<BigDecimal> shares = splitTotal(total, players.size());
        for (int i = 0; i < players.size(); i++) {
            reservation.addPlayer(new PlayerShare(players.get(i), shares.get(i)));
        }
    }

    /**
     * Splits a total between players so that the shares add up to the total exactly.
     * Everyone gets the same amount rounded DOWN to the cent and the cents left over go to the first player,
     * e.g. 10.00 / 3 = 3.34 + 3.33 + 3.33. Rounding down (not HALF_UP) means the left-over is never negative.
     */
    public List<BigDecimal> splitTotal(BigDecimal total, int numberOfPlayers) {
        if (numberOfPlayers < 1) {
            throw new IllegalArgumentException("A total can only be split between 1 or more players");
        }
        BigDecimal count = BigDecimal.valueOf(numberOfPlayers);
        BigDecimal equalShare = total.divide(count, 2, RoundingMode.DOWN);
        BigDecimal leftOver = total.subtract(equalShare.multiply(count));

        List<BigDecimal> shares = new ArrayList<>();
        shares.add(equalShare.add(leftOver));
        for (int i = 1; i < numberOfPlayers; i++) {
            shares.add(equalShare);
        }
        return shares;
    }

    // The rules never overlap (peak from 18:00, off-peak before), so the first one that applies is the only one
    private PricingRule findRule(LocalDateTime start) {
        for (PricingRule rule : pricingRules) {
            if (rule.appliesTo(start)) {
                return rule;
            }
        }
        throw new IllegalStateException("No pricing rule covers a slot starting at " + start.toLocalTime());
    }
}
