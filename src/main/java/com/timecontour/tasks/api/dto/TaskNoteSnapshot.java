package com.timecontour.tasks.api.dto;

import java.time.Instant;

public record TaskNoteSnapshot(Instant at, String text) {
}
