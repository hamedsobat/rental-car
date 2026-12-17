package com.hamedsobat.carrental.service;

import com.hamedsobat.carrental.entity.OutboxEventEntity;
import com.hamedsobat.carrental.entity.ReservationEntity;
import com.hamedsobat.carrental.messaging.event.ReservationEvent;
import com.hamedsobat.carrental.messaging.event.ReservationEventType;
import com.hamedsobat.carrental.repository.OutboxEventRepository;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** Records audit and delivery intent inside the reservation transaction. */
@Service
public class ReservationEventService {
    @Autowired
    private AuditService auditService;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String actorId, ReservationEntity reservation, ReservationEventType eventType) {
        ReservationEvent event = new ReservationEvent(
                UUID.randomUUID(),
                eventType.name(),
                reservation.getId(),
                reservation.getReference(),
                reservation.getCustomerId());

        auditService.record(actorId, event.type(), event.reservationId().toString(),
                Map.of("reference", event.reference()));
        String payload = objectMapper.writeValueAsString(event);
        outboxEventRepository.save(new OutboxEventEntity(event.eventId(), event.type(), payload));
    }
}
