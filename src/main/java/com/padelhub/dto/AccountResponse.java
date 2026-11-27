package com.padelhub.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * A member's invoices and what they still owe. Nothing here is stored: InvoiceService works it out from the
 * invoices. outstandingBalance = totalInvoiced - totalPaid, counting only invoices that are payable.
 * totalRefunded is the money the club has given back.
 */
public record AccountResponse(Long memberId, String memberCode, String fullName, BigDecimal totalInvoiced,
                              BigDecimal totalPaid, BigDecimal outstandingBalance, BigDecimal totalRefunded,
                              List<InvoiceResponse> invoices) {
}
