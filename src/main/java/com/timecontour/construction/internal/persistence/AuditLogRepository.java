package com.timecontour.construction.internal.persistence;

import com.timecontour.construction.internal.application.port.out.AuditLogStore;
import com.timecontour.construction.internal.domain.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID>, AuditLogStore {
    List<AuditLog> findTop100ByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
