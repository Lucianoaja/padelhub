package com.padelhub.controller;

import com.padelhub.dto.PayoutRequest;
import com.padelhub.dto.PayoutResponse;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import com.padelhub.service.PayoutService;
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

/**
 * Coach payouts. The manager creates them; a coach reads their own here or at /api/me/payouts.
 */
@RestController
@RequestMapping("/api")
@Tag(name = "Coach payouts", description = "What the club pays coaches. Send X-Username.")
public class PayoutController {

    private final PayoutService payoutService;
    private final AppUserService userService;

    public PayoutController(PayoutService payoutService, AppUserService userService) {
        this.payoutService = payoutService;
        this.userService = userService;
    }

    @PostMapping("/payouts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Pay a coach for the COMPLETED, fully paid lessons of a period: PERCENTAGE of lesson "
            + "revenue (rate 0-100) or HOURLY_FEE (rate per hour taught) (MANAGER)")
    public PayoutResponse create(@RequestHeader("X-Username") String username,
                                 @Valid @RequestBody PayoutRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return PayoutResponse.from(payoutService.createPayout(request, currentUser));
    }

    @GetMapping("/coaches/{coachId}/payouts")
    @Operation(summary = "A coach's payouts (MANAGER, or the coach themselves)")
    public List<PayoutResponse> getCoachPayouts(@RequestHeader("X-Username") String username,
                                                @PathVariable Long coachId) {
        AppUser currentUser = userService.getActiveUser(username);
        return payoutService.getPayouts(coachId, currentUser).stream().map(PayoutResponse::from).toList();
    }
}
