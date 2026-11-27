package com.padelhub.controller;

import com.padelhub.dto.PlanRequest;
import com.padelhub.dto.PlanResponse;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import com.padelhub.service.MembershipPlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * Reading plans needs no login (it is the public price list). Changes need X-Username of a manager.
 */
@RestController
@RequestMapping("/api/plans")
@Tag(name = "Membership plans", description = "The club's plans. Changes are for the MANAGER.")
public class MembershipPlanController {

    private final MembershipPlanService planService;
    private final AppUserService userService;

    public MembershipPlanController(MembershipPlanService planService, AppUserService userService) {
        this.planService = planService;
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "List all plans (public)")
    public List<PlanResponse> getAll() {
        return planService.getAllPlans().stream().map(PlanResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "One plan (public)")
    public PlanResponse getOne(@PathVariable Long id) {
        return PlanResponse.from(planService.getPlan(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a plan (MANAGER)")
    public PlanResponse create(@RequestHeader("X-Username") String username,
                               @Valid @RequestBody PlanRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return PlanResponse.from(planService.createPlan(request, currentUser));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change fee, quota, booking window or discount (MANAGER)")
    public PlanResponse update(@RequestHeader("X-Username") String username, @PathVariable Long id,
                               @Valid @RequestBody PlanRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return PlanResponse.from(planService.updatePlan(id, request, currentUser));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a plan that no member uses (MANAGER)")
    public void delete(@RequestHeader("X-Username") String username, @PathVariable Long id) {
        AppUser currentUser = userService.getActiveUser(username);
        planService.deletePlan(id, currentUser);
    }
}
