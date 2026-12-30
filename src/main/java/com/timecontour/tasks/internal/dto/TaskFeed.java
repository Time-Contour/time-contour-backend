package com.timecontour.tasks.internal.dto;

import java.time.*;
import java.util.List;
import java.util.UUID;

public record TaskFeed(List<TaskView> items, long total, List<UUID> creatable) {
}
