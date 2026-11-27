package com.padelhub;

import com.padelhub.model.AppUser;
import com.padelhub.model.Coach;
import com.padelhub.model.Court;
import com.padelhub.model.IndoorCourt;
import com.padelhub.model.Member;
import com.padelhub.model.MembershipPlan;
import com.padelhub.model.OutdoorCourt;
import com.padelhub.model.Role;
import com.padelhub.rule.OffPeakPricing;
import com.padelhub.rule.PeakHourPricing;
import com.padelhub.service.PricingService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Small factory methods so every test can build valid objects in one line
 * and only spell out the values that matter for that test.
 */
public final class TestData {

    private TestData() {
    }

    public static AppUser user(String username, Role role) {
        return new AppUser(username, "secret123", "Test " + username, username + "@padelhub.test", role);
    }

    /** Standard plan: 8 bookings a month, 7 days ahead, 5% discount. */
    public static MembershipPlan standardPlan() {
        return new MembershipPlan("Standard", new BigDecimal("49.90"), 8, 7, new BigDecimal("5"));
    }

    /** Premium plan: 20 bookings a month, 14 days ahead, 10% discount. */
    public static MembershipPlan premiumPlan() {
        return new MembershipPlan("Premium", new BigDecimal("79.90"), 20, 14, new BigDecimal("10"));
    }

    /** The real PricingService with the club's two pricing rules, as Spring builds it. */
    public static PricingService pricingService() {
        return new PricingService(List.of(new PeakHourPricing(), new OffPeakPricing()));
    }

    public static Member member(String username) {
        return member(username, "MEM-0001");
    }

    public static Member member(String username, String memberCode) {
        return member(username, memberCode, standardPlan());
    }

    public static Member member(String username, String memberCode, MembershipPlan plan) {
        return new Member(memberCode, user(username, Role.MEMBER), "+34 600 000 000",
                LocalDate.of(2026, 1, 15), plan);
    }

    public static Coach coach(String username) {
        return new Coach(user(username, Role.COACH), "Advanced", new BigDecimal("30.00"));
    }

    public static Court indoorCourt() {
        return new IndoorCourt("Indoor 1", new BigDecimal("24.00"));
    }

    public static Court outdoorCourt() {
        return new OutdoorCourt("Outdoor 1", new BigDecimal("24.00"));
    }

    /**
     * A start time relative to today, so tests never go out of date (like the DataLoader does).
     * Real slots start at 08:00, 09:30, 11:00 ... 21:30.
     */
    public static LocalDateTime slot(int daysFromToday, int hour, int minute) {
        return LocalDate.now().plusDays(daysFromToday).atTime(hour, minute);
    }
}
