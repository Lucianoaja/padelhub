package com.padelhub.model;

/**
 * CHARGE = the member owes money for a reservation, CANCELLATION_FEE = penalty for a late cancel,
 * REFUND = the club gives money back.
 */
public enum InvoiceType {
    CHARGE,
    CANCELLATION_FEE,
    REFUND
}
