package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.domain.AuditLog;
import com.timecontour.construction.internal.domain.Project;
import com.timecontour.construction.internal.persistence.AuditLogRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void record(
            Project project,
            UUID actorId,
            String entityType,
            UUID entityId,
            String action,
            String details
    ) {
        AuditLog entry = AuditLog.builder()
                .project(project)
                .actorUserId(actorId)
                .entityType(entityType)
                .entityId(entityId)
                .action(action)
                .details(details)
                .build();
        auditLogRepository.save(entry);
    }
}
