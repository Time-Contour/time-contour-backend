package com.timecontour.tasks.api.dto;

import java.time.*;
import java.util.UUID;

public record TaskLink(UUID id, String code, String title, boolean readable) {
}
