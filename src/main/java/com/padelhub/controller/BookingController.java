package com.padelhub.controller;

import com.padelhub.dto.BookingRequest;
import com.padelhub.dto.PriceQuoteResponse;
import com.padelhub.dto.ReservationResponse;
import com.padelhub.dto.SlotHoldResponse;
import com.padelhub.dto.SlotRequest;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import com.padelhub.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/**
 * Court bookings. Optional first step: hold the slot for 5 minutes. Then book it.
 * To see bookings use /api/reservations (staff) or /api/me/reservations (members).
 */
@RestController
@RequestMapping("/api/bookings")
@Tag(name = "Court bookings", description = "Hold a slot, book a court, move a booking. Send X-Username.")
public class BookingController {

    private final BookingService bookingService;
    private final AppUserService userService;

    public BookingController(BookingService bookingService, AppUserService userService) {
        this.bookingService = bookingService;
        this.userService = userService;
    }

    @PostMapping("/holds")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Hold a slot for 5 minutes while you get ready to book it (MEMBER, RECEPTIONIST)")
    public SlotHoldResponse hold(@RequestHeader("X-Username") String username,
                                 @Valid @RequestBody SlotRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return SlotHoldResponse.from(bookingService.holdSlot(request, currentUser));
    }

    @GetMapping("/quote")
    @Operation(summary = "What a slot would cost me, e.g. ?courtId=1&startTime=2026-12-01T18:30:00, with the steps: "
            + "court price, peak or off-peak, my plan discount (MEMBER). Nothing is booked")
    public PriceQuoteResponse quote(@RequestHeader("X-Username") String username, @RequestParam Long courtId,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                                    LocalDateTime startTime) {
        AppUser currentUser = userService.getActiveUser(username);
        return bookingService.quotePrice(courtId, startTime, currentUser);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Book a court for 1-4 players (MEMBER for themselves, RECEPTIONIST for anyone)")
    public ReservationResponse book(@RequestHeader("X-Username") String username,
                                    @Valid @RequestBody BookingRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return ReservationResponse.from(bookingService.bookCourt(request, currentUser));
    }

    @PutMapping("/{id}/slot")
    @Operation(summary = "Move a booking to another court and/or time (RECEPTIONIST)")
    public ReservationResponse reschedule(@RequestHeader("X-Username") String username, @PathVariable Long id,
                                          @Valid @RequestBody SlotRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return ReservationResponse.from(bookingService.rescheduleBooking(id, request, currentUser));
    }
}
