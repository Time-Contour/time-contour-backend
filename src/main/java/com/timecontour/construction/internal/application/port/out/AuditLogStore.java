package com.timecontour.construction.internal.application.port.out;

import com.timecontour.construction.internal.domain.AuditLog;

import java.util.List;
import java.util.UUID;

public interface AuditLogStore {

    <S extends AuditLog> S save(S auditLog);

    List<AuditLog> findTop100ByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
