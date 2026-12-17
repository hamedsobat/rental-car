package com.hamedsobat.carrental.messaging;

import com.hamedsobat.carrental.config.RabbitMqConfiguration;
import com.hamedsobat.carrental.messaging.event.ReservationEvent;
import com.hamedsobat.carrental.service.NotificationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name="app.outbox.enabled", havingValue="true")
public class NotificationEventListener {
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private ObjectMapper objectMapper;

    @RabbitListener(queues=RabbitMqConfiguration.QUEUE)
    public void receive(String payload) {
        notificationService.process(objectMapper.readValue(payload, ReservationEvent.class));
    }
}
