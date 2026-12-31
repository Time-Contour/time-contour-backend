package com.timecontour.tasks.internal.dto;

import java.time.*;
import java.util.*;

public record TaskCommentView(UUID id, UUID authorUserId, String text, Instant createdAt) {
}
