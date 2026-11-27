package com.padelhub.repository;

import com.padelhub.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    /** Newest first. The id breaks ties between rows saved at the same moment. */
    List<AuditLog> findAllByOrderByTimestampDescIdDesc();
}
