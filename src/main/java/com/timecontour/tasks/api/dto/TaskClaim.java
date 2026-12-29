package com.timecontour.tasks.api.dto;

import java.time.*;
import java.util.List;
import java.util.UUID;

public record TaskClaim(UUID project, UUID anchor, UUID token, List<TaskSnapshot> group) {
}
