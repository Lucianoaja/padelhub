package com.padelhub.controller;

import com.padelhub.dto.AccountResponse;
import com.padelhub.dto.NotificationResponse;
import com.padelhub.dto.PayoutResponse;
import com.padelhub.dto.ReservationResponse;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import com.padelhub.service.InvoiceService;
import com.padelhub.service.NotificationService;
import com.padelhub.service.PayoutService;
import com.padelhub.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * The acting user's own data, so a member never has to know (or guess) other people's ids.
 */
@RestController
@RequestMapping("/api/me")
@Tag(name = "Me", description = "My own reservations, invoices, payouts and notifications. "
        + "Send X-Username, e.g. member1 or coach1.")
public class MeController {

    private final ReservationService reservationService;
    private final InvoiceService invoiceService;
    private final PayoutService payoutService;
    private final NotificationService notificationService;
    private final AppUserService userService;

    public MeController(ReservationService reservationService, InvoiceService invoiceService,
                        PayoutService payoutService, NotificationService notificationService,
                        AppUserService userService) {
        this.reservationService = reservationService;
        this.invoiceService = invoiceService;
        this.payoutService = payoutService;
        this.notificationService = notificationService;
        this.userService = userService;
    }

    @GetMapping("/reservations")
    @Operation(summary = "In date order: reservations I play in (MEMBER) or lessons I teach (COACH)")
    public List<ReservationResponse> getMyReservations(@RequestHeader("X-Username") String username) {
        AppUser currentUser = userService.getActiveUser(username);
        return reservationService.getMyReservations(currentUser).stream().map(ReservationResponse::from).toList();
    }

    @GetMapping("/invoices")
    @Operation(summary = "My invoices and outstanding balance = total invoiced - total paid (MEMBER)")
    public AccountResponse getMyInvoices(@RequestHeader("X-Username") String username) {
        AppUser currentUser = userService.getActiveUser(username);
        return invoiceService.getMyAccount(currentUser);
    }

    @GetMapping("/payouts")
    @Operation(summary = "What the club has paid me for my lessons (COACH)")
    public List<PayoutResponse> getMyPayouts(@RequestHeader("X-Username") String username) {
        AppUser currentUser = userService.getActiveUser(username);
        return payoutService.getMyPayouts(currentUser).stream().map(PayoutResponse::from).toList();
    }

    @GetMapping("/notifications")
    @Operation(summary = "My notifications, newest first, e.g. reminders the day before I play (any user)")
    public List<NotificationResponse> getMyNotifications(@RequestHeader("X-Username") String username) {
        AppUser currentUser = userService.getActiveUser(username);
        return notificationService.getMyNotifications(currentUser).stream().map(NotificationResponse::from).toList();
    }

    @PatchMapping("/notifications/{id}/read")
    @Operation(summary = "Mark one of my notifications as read")
    public NotificationResponse markAsRead(@RequestHeader("X-Username") String username, @PathVariable Long id) {
        AppUser currentUser = userService.getActiveUser(username);
        return NotificationResponse.from(notificationService.markAsRead(id, currentUser));
    }
}
