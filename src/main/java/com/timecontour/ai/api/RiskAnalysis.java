package com.timecontour.ai.api;

import java.util.*;

public interface RiskAnalysis {
    record Result(List<Finding> risks) {}
    record Recommendation(String title,String responsibleRole) {}
    record Finding(String category,List<UUID> causeTaskIds,List<UUID> affectedTaskIds,String severity,
                   String title,String description,List<String> evidence,String potentialConsequences,
                   List<Recommendation> recommendations) {}
    Result analyze(RiskContext context);
    String provider();
}
