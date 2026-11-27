package com.padelhub.dto;

import com.padelhub.model.AuditAction;
import com.padelhub.model.AuditLog;

import java.time.LocalDateTime;

/**
 * One row of the audit log: who did what to which entity, the old and the new value, and when.
 * username is empty when the system itself made the change.
 */
public record AuditLogResponse(Long id, LocalDateTime timestamp, String username, AuditAction action,
                               String entityType, Long entityId, String oldValue, String newValue) {

    public static AuditLogResponse from(AuditLog row) {
        String username = null;
        if (row.getUser() != null) {
            username = row.getUser().getUsername();
        }
        return new AuditLogResponse(row.getId(), row.getTimestamp(), username, row.getAction(), row.getEntityType(),
                row.getEntityId(), row.getOldValue(), row.getNewValue());
    }
}
