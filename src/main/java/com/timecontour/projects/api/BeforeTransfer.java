package com.timecontour.projects.api;

import java.util.UUID;

public record BeforeTransfer(UUID projectId, UUID memberId, UUID departmentId) {
}
