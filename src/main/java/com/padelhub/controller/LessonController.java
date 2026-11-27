package com.padelhub.controller;

import com.padelhub.dto.ClinicResponse;
import com.padelhub.dto.LessonRequest;
import com.padelhub.dto.PlayerRequest;
import com.padelhub.dto.ReservationResponse;
import com.padelhub.dto.SlotRequest;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import com.padelhub.service.LessonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Private lessons and group clinics. To see one lesson use /api/reservations/{id};
 * attendance is marked at /api/reservations/{id}/attendance.
 */
@RestController
@RequestMapping("/api/lessons")
@Tag(name = "Lessons", description = "Private lessons and group clinics with a coach. Send X-Username.")
public class LessonController {

    private final LessonService lessonService;
    private final AppUserService userService;

    public LessonController(LessonService lessonService, AppUserService userService) {
        this.lessonService = lessonService;
        this.userService = userService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a PRIVATE_LESSON or GROUP_CLINIC (COACH for themselves, RECEPTIONIST for any coach)")
    public ReservationResponse create(@RequestHeader("X-Username") String username,
                                      @Valid @RequestBody LessonRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return ReservationResponse.from(lessonService.createLesson(request, currentUser));
    }

    @GetMapping("/clinics")
    @Operation(summary = "Upcoming group clinics with free places (public)")
    public List<ClinicResponse> getOpenClinics() {
        return lessonService.getOpenClinics().stream().map(ClinicResponse::from).toList();
    }

    @PostMapping("/{id}/players")
    @Operation(summary = "Join a group clinic (MEMBER adds themselves, RECEPTIONIST adds anyone)")
    public ReservationResponse join(@RequestHeader("X-Username") String username, @PathVariable Long id,
                                    @Valid @RequestBody PlayerRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return ReservationResponse.from(lessonService.joinClinic(id, request.memberId(), currentUser));
    }

    @PutMapping("/{id}/slot")
    @Operation(summary = "Move a lesson to another court and/or time (COACH own lessons, RECEPTIONIST)")
    public ReservationResponse reschedule(@RequestHeader("X-Username") String username, @PathVariable Long id,
                                          @Valid @RequestBody SlotRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return ReservationResponse.from(lessonService.rescheduleLesson(id, request, currentUser));
    }
}
