package com.finflow.identity.shared.outbox;

import java.time.Clock;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Appends domain events to outbox_event inside the caller's tenant transaction (FR-PLATFORM-003). */
@Component
@RequiredArgsConstructor
public class OutboxEventWriter {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public UUID write(
            UUID organizationId,
            String aggregateType,
            UUID aggregateId,
            String eventType,
            int eventVersion,
            Object payload,
            String correlationId,
            String causationId) {
        UUID eventId = UUID.randomUUID();
        String jsonPayload = objectMapper.writeValueAsString(payload);
        OutboxEventEntity entity = OutboxEventEntity.create(
                eventId,
                organizationId,
                aggregateType,
                aggregateId,
                eventType,
                eventVersion,
                jsonPayload,
                correlationId,
                causationId,
                clock.instant());
        outboxEventRepository.save(entity);
        return eventId;
    }
}
