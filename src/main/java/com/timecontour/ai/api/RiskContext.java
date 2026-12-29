package com.timecontour.ai.api;

import com.timecontour.ai.api.dto.RiskTaskFact;
import java.time.LocalDate;
import java.util.*;

public record RiskContext(String revision, LocalDate today, List<RiskTaskFact> tasks) {

}
