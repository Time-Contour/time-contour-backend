package com.timecontour.tasks.api.dto;

import java.time.*;
import java.util.List;
import java.util.UUID;

public record TaskClaim(UUID projectId, UUID anchorTaskId, UUID claimToken, List<TaskSnapshot> snapshots, List<UUID> reservedTaskIds) {
}
