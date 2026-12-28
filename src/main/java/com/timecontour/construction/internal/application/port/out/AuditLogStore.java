package com.timecontour.construction.internal.application.port.out;

import com.timecontour.construction.internal.domain.AuditLog;

import java.util.List;
import java.util.UUID;

public interface AuditLogStore {

    AuditLog save(AuditLog auditLog);

    List<AuditLog> findTop100ByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
