package com.timecontour.integration.keycloak;

import com.timecontour.dto.KeycloakUserEventDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class KafkaKeycloakEventListener {

    private final KeycloakEventHandler keycloakEventHandler;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "${app.kafka.topics.keycloak-user-events}")
    public void handleUserEvent(
            ConsumerRecord<String, String> record,
            Acknowledgment acknowledgment
    ) {
        log.debug("Received message from Keycloak: {}", record);

        KeycloakUserEventDto event = objectMapper.readValue(record.value(), KeycloakUserEventDto.class);

        log.info(
                "Received Keycloak event: type={}, userId={}, partition={}, offset={}",
                event.eventType(),
                event.userId(),
                record.partition(),
                record.offset()
        );

        keycloakEventHandler.handle(event);

        acknowledgment.acknowledge();
    }
}