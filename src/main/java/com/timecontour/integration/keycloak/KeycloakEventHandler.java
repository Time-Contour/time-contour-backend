package com.timecontour.integration.keycloak;

import com.timecontour.dto.KeycloakUserEventDto;
import jakarta.validation.constraints.NotNull;

public interface KeycloakEventHandler {

    void handle(@NotNull KeycloakUserEventDto event);

}
