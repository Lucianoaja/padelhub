package com.padelhub.model;

/**
 * The money changes the audit log records. Each action also knows what kind of thing it changed,
 * so the audit row's entity_type always matches its action.
 */
public enum AuditAction {
    COURT_CREATED("Court"),
    COURT_PRICE_CHANGED("Court"),
    PLAN_CREATED("MembershipPlan"),
    PLAN_CHANGED("MembershipPlan"),
    PLAN_DELETED("MembershipPlan"),
    PAYMENT_RECORDED("Invoice"),
    REFUND_ISSUED("Invoice"),
    CANCELLATION_FEE_ISSUED("Invoice"),
    PAYOUT_CREATED("CoachPayout");

    private final String entityType;

    AuditAction(String entityType) {
        this.entityType = entityType;
    }

    public String getEntityType() {
        return entityType;
    }
}
