package com.padelhub.dto;

import com.padelhub.model.Invoice;
import com.padelhub.model.InvoiceType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * One invoice with its payments. payable is false for refunds (money back to the member)
 * and for the charge of a reservation that was cancelled or missed, which a fee replaced.
 */
public record InvoiceResponse(Long id, InvoiceType type, String memberCode, Long reservationId, BigDecimal amount,
                              BigDecimal paid, BigDecimal outstanding, boolean payable, LocalDateTime issuedAt,
                              List<PaymentResponse> payments) {

    public static InvoiceResponse from(Invoice invoice) {
        Long reservationId = null;
        if (invoice.getReservation() != null) {
            reservationId = invoice.getReservation().getId();
        }
        List<PaymentResponse> payments = invoice.getPayments().stream().map(PaymentResponse::from).toList();

        return new InvoiceResponse(invoice.getId(), invoice.getType(), invoice.getMember().getMemberCode(),
                reservationId, invoice.getAmount(), invoice.getTotalPaid(), invoice.getOutstanding(),
                invoice.isPayable(), invoice.getIssuedAt(), payments);
    }
}
