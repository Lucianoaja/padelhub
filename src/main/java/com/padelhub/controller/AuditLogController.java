package com.padelhub.controller;

import com.padelhub.dto.AuditLogResponse;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import com.padelhub.service.AuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * The audit log is read-only: the services write it, the manager reads it.
 */
@RestController
@RequestMapping("/api/audit-log")
@Tag(name = "Audit log", description = "Who changed prices, plans, payments, refunds, fees and payouts. "
        + "Send X-Username.")
public class AuditLogController {

    private final AuditService auditService;
    private final AppUserService userService;

    public AuditLogController(AuditService auditService, AppUserService userService) {
        this.auditService = auditService;
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "Every audited change, newest first (MANAGER)")
    public List<AuditLogResponse> getAuditLog(@RequestHeader("X-Username") String username) {
        AppUser currentUser = userService.getActiveUser(username);
        return auditService.getAuditLog(currentUser).stream().map(AuditLogResponse::from).toList();
    }
}
