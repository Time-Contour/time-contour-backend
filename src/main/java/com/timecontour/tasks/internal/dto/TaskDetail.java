package com.timecontour.tasks.internal.dto;

import java.time.*;
import java.util.List;
import java.util.UUID;

public record TaskDetail(TaskView task, List<TaskView> related, List<UUID> assignees) {
}
