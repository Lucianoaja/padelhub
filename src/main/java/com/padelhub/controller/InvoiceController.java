package com.padelhub.controller;

import com.padelhub.dto.AccountResponse;
import com.padelhub.dto.InvoiceResponse;
import com.padelhub.dto.PaymentRequest;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import com.padelhub.service.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Invoices are created by the system (booking, joining a clinic, cancelling, no-shows).
 * People read them and the reception desk records payments against them.
 * A member reads their own invoices at /api/me/invoices.
 */
@RestController
@RequestMapping("/api")
@Tag(name = "Invoices and payments", description = "Balances, invoices and payments. Send X-Username.")
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final AppUserService userService;

    public InvoiceController(InvoiceService invoiceService, AppUserService userService) {
        this.invoiceService = invoiceService;
        this.userService = userService;
    }

    @GetMapping("/members/{memberId}/invoices")
    @Operation(summary = "A member's invoices and outstanding balance (RECEPTIONIST, MANAGER, or the member)")
    public AccountResponse getMemberInvoices(@RequestHeader("X-Username") String username,
                                             @PathVariable Long memberId) {
        AppUser currentUser = userService.getActiveUser(username);
        return invoiceService.getAccount(memberId, currentUser);
    }

    @PostMapping("/invoices/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record money received for an invoice, never more than is still owed (RECEPTIONIST)")
    public InvoiceResponse recordPayment(@RequestHeader("X-Username") String username, @PathVariable Long id,
                                         @Valid @RequestBody PaymentRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return InvoiceResponse.from(invoiceService.recordPayment(id, request, currentUser));
    }
}
