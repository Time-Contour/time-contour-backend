package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.application.port.out.AuditLogStore;
import com.timecontour.construction.internal.domain.AuditLog;
import com.timecontour.construction.internal.projects.domain.Project;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AuditLogService {

    private final AuditLogStore auditLogRepository;

    public AuditLogService(AuditLogStore auditLogRepository) {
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
