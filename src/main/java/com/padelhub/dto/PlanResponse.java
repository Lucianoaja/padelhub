package com.padelhub.dto;

import com.padelhub.model.MembershipPlan;

import java.math.BigDecimal;

public record PlanResponse(Long id, String name, BigDecimal monthlyFee, int monthlyBookingQuota,
                           int advanceBookingDays, BigDecimal discountPercent) {

    public static PlanResponse from(MembershipPlan plan) {
        return new PlanResponse(plan.getId(), plan.getName(), plan.getMonthlyFee(),
                plan.getMonthlyBookingQuota(), plan.getAdvanceBookingDays(), plan.getDiscountPercent());
    }
}
