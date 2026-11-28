package com.timecontour.integration.keycloak;

import com.timecontour.dto.KeycloakUserEventDto;
import com.timecontour.service.UserService;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakEventHandlerImpl implements KeycloakEventHandler {

    private final UserService userService;

    @Override
    public void handle(@NonNull KeycloakUserEventDto event) {
        switch (event.eventType()) {
            case REGISTER -> userService.registerUser(
                    event.userId(),
                    event.details().get("email")
            );

            case UPDATE_EMAIL -> userService.updateEmail(
                    event.userId(),
                    event.details().get("updated_email")
            );

            case DELETE_ACCOUNT -> userService.deleteUser(
                    event.userId()
            );

            default -> log.debug(
                    "Ignoring Keycloak event: type={}, keycloakId={}",
                    event.eventType(),
                    event.userId()
            );
        }
    }

}