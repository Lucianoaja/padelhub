package com.padelhub.controller;

import com.padelhub.dto.CourtResponse;
import com.padelhub.dto.CourtStatusRequest;
import com.padelhub.dto.CreateCourtRequest;
import com.padelhub.dto.SlotResponse;
import com.padelhub.dto.UpdateCourtRequest;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import com.padelhub.service.AvailabilityService;
import com.padelhub.service.CourtService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Reading courts needs no login. Changes need the X-Username header.
 * There is no DELETE: old reservations point to courts, so a court is put in MAINTENANCE instead.
 */
@RestController
@RequestMapping("/api/courts")
@Tag(name = "Courts", description = "Indoor and outdoor courts, prices and status.")
public class CourtController {

    private final CourtService courtService;
    private final AvailabilityService availabilityService;
    private final AppUserService userService;

    public CourtController(CourtService courtService, AvailabilityService availabilityService,
                           AppUserService userService) {
        this.courtService = courtService;
        this.availabilityService = availabilityService;
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "List all courts (public)")
    public List<CourtResponse> getAll() {
        return courtService.getAllCourts().stream().map(CourtResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "One court (public)")
    public CourtResponse getOne(@PathVariable Long id) {
        return CourtResponse.from(courtService.getCourt(id));
    }

    @GetMapping("/{id}/slots")
    @Operation(summary = "Timetable of one day, e.g. ?date=2026-12-01 (public)",
            description = "Every 90-minute slot from 08:00 to 23:00 as FREE, HELD, BOOKED or CLOSED. "
                    + "Held slots are shown to everyone, read-only, with heldUntil, so nobody thinks they are free; "
                    + "only the user holding a slot can book it until then.")
    public List<SlotResponse> getSlots(@PathVariable Long id,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return availabilityService.getDaySlots(id, date);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an INDOOR or OUTDOOR court (MANAGER)")
    public CourtResponse create(@RequestHeader("X-Username") String username,
                                @Valid @RequestBody CreateCourtRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return CourtResponse.from(courtService.createCourt(request, currentUser));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change name and base price (MANAGER)")
    public CourtResponse update(@RequestHeader("X-Username") String username, @PathVariable Long id,
                                @Valid @RequestBody UpdateCourtRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return CourtResponse.from(courtService.updateCourt(id, request, currentUser));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Set AVAILABLE, MAINTENANCE or CLOSED_WEATHER (RECEPTIONIST, MANAGER)")
    public CourtResponse changeStatus(@RequestHeader("X-Username") String username, @PathVariable Long id,
                                      @Valid @RequestBody CourtStatusRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return CourtResponse.from(courtService.changeStatus(id, request.status(), currentUser));
    }
}
