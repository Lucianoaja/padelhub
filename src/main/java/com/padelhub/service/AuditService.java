package com.padelhub.service;

import com.padelhub.model.AppUser;
import com.padelhub.model.AuditAction;
import com.padelhub.model.AuditLog;
import com.padelhub.model.Role;
import com.padelhub.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * The audit log: the services that change prices, plans, payments, refunds, fees and payouts call record()
 * right after the change, inside the same transaction. Only the MANAGER can read the log.
 */
@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /** Saves one row: who did it, what, to which entity, old value -> new value, and when (now). */
    public void record(AppUser user, AuditAction action, Long entityId, String oldValue, String newValue) {
        auditLogRepository.save(new AuditLog(user, action, entityId, oldValue, newValue, LocalDateTime.now()));
    }

    public List<AuditLog> getAuditLog(AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "see the audit log", Role.MANAGER);
        return auditLogRepository.findAllByOrderByTimestampDescIdDesc();
    }
}
