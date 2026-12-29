package com.timecontour.risks.internal.dto;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.tasks.api.dto.TaskClaim;
import java.security.*;
import java.time.*;
import java.util.*;

public record RiskJob(TaskClaim claim, RiskContext input, String hash) {
}
