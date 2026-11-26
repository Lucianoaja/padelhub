package com.padelhub.controller;

import com.padelhub.dto.AttendanceRequest;
import com.padelhub.dto.InvoiceResponse;
import com.padelhub.dto.ReservationResponse;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import com.padelhub.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reservations")
@Tag(name = "Reservations", description = "Court bookings, lessons and clinics. Send X-Username.")
public class ReservationController {

    private final ReservationService reservationService;
    private final AppUserService userService;

    public ReservationController(ReservationService reservationService, AppUserService userService) {
        this.reservationService = reservationService;
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "Every reservation on one day, e.g. ?date=2026-12-01 (RECEPTIONIST, MANAGER, ADMIN)")
    public List<ReservationResponse> getByDay(@RequestHeader("X-Username") String username,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                              LocalDate date) {
        AppUser currentUser = userService.getActiveUser(username);
        return reservationService.getReservationsOn(date, currentUser).stream()
                .map(ReservationResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "One reservation (staff, its players, or the coach of a lesson)")
    public ReservationResponse getOne(@RequestHeader("X-Username") String username, @PathVariable Long id) {
        AppUser currentUser = userService.getActiveUser(username);
        return ReservationResponse.from(reservationService.getReservation(id, currentUser));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel before it starts: free 24 h or more ahead, then 50% (MEMBER: bookings they made, "
            + "COACH: own lessons, always free, RECEPTIONIST: any). Returns the fee and refund invoices issued")
    public List<InvoiceResponse> cancel(@RequestHeader("X-Username") String username, @PathVariable Long id) {
        AppUser currentUser = userService.getActiveUser(username);
        return reservationService.cancelReservation(id, currentUser).stream().map(InvoiceResponse::from).toList();
    }

    @PatchMapping("/{id}/attendance")
    @Operation(summary = "After it starts: COMPLETED, or NO_SHOW which costs each player 100% "
            + "(RECEPTIONIST, or the COACH of the lesson)")
    public ReservationResponse markAttendance(@RequestHeader("X-Username") String username, @PathVariable Long id,
                                              @Valid @RequestBody AttendanceRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return ReservationResponse.from(reservationService.markAttendance(id, request.status(), currentUser));
    }
}
