package com.padelhub.dto;

import com.padelhub.model.Payment;
import com.padelhub.model.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One payment made on an invoice and the staff member who recorded it.
 */
public record PaymentResponse(Long id, BigDecimal amount, PaymentMethod method, LocalDateTime paidAt,
                              String recordedBy) {

    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(payment.getId(), payment.getAmount(), payment.getMethod(), payment.getPaidAt(),
                payment.getRecordedBy().getUsername());
    }
}
