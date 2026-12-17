package com.hamedsobat.carrental.config;

import com.hamedsobat.carrental.messaging.MessagePublisher;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name="app.outbox.enabled", havingValue="true")
public class RabbitMqConfiguration {
    public static final String QUEUE = "drive.notifications";

    @Bean
    Declarables eventTopology() {
        return new Declarables(new DirectExchange("drive.events", true, false),
                new DirectExchange("drive.dead", true, false),
                QueueBuilder.durable(QUEUE).deadLetterExchange("drive.dead").deadLetterRoutingKey("failed").build(),
                QueueBuilder.durable("drive.notifications.failed").build(),
                new Binding(QUEUE, Binding.DestinationType.QUEUE, "drive.events", "reservation", null),
                new Binding("drive.notifications.failed", Binding.DestinationType.QUEUE, "drive.dead", "failed", null));
    }

    @Bean
    MessagePublisher rabbitPublisher(RabbitTemplate rabbit) {
        return payload -> {
            var correlation = new CorrelationData(UUID.randomUUID().toString());
            rabbit.convertAndSend("drive.events", "reservation", payload, correlation);
            var confirmation = correlation.getFuture().get(3, TimeUnit.SECONDS);
            if (!confirmation.ack() || correlation.getReturned() != null) {
                throw new IllegalStateException("Broker did not confirm delivery to the notification queue");
            }
        };
    }
}
