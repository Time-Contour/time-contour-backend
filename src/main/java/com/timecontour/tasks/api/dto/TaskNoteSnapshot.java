package com.timecontour.tasks.api.dto;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public record TaskNoteSnapshot(Instant at, String text, LocalDate date, BigDecimal volume, Integer workers,
                               BigDecimal downtime, String reason) {
}
