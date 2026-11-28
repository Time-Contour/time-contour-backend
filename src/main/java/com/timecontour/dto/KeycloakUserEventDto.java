package com.timecontour.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.timecontour.enums.KeycloakEventType;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record KeycloakUserEventDto(
        String realmId,
        String realmName,
        String clientId,
        String userId,
        String ipAddress,
        KeycloakEventType eventType,
        long time,
        Map<String, String> details
) {
}