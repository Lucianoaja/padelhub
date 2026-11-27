package com.padelhub.controller;

import com.padelhub.dto.CoachResponse;
import com.padelhub.dto.CreateCoachRequest;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import com.padelhub.service.CoachService;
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

import java.util.List;

@RestController
@RequestMapping("/api/coaches")
@Tag(name = "Coaches", description = "The club's coaches. Reading is public; the ADMIN registers new coaches.")
public class CoachController {

    private final CoachService coachService;
    private final AppUserService userService;

    public CoachController(CoachService coachService, AppUserService userService) {
        this.coachService = coachService;
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "List all coaches with level and hourly rate (public)")
    public List<CoachResponse> getAll() {
        return coachService.getAllCoaches().stream().map(CoachResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "One coach (public)")
    public CoachResponse getOne(@PathVariable Long id) {
        return CoachResponse.from(coachService.getCoach(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a coach: COACH login + coach profile (ADMIN)")
    public CoachResponse register(@RequestHeader("X-Username") String username,
                                  @Valid @RequestBody CreateCoachRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return CoachResponse.from(coachService.registerCoach(request, currentUser));
    }
}
