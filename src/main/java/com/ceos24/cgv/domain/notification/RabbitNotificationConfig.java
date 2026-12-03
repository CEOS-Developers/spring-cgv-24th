package com.ceos24.cgv.domain.notification;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(prefix = "notification", name = "transport", havingValue = "rabbit")
public class RabbitNotificationConfig {
    public static final String EXCHANGE = "reservation.events";
    public static final String QUEUE = "reservation.confirmed.notification";
    public static final String DEAD_EXCHANGE = "reservation.events.dead";
    public static final String DEAD_QUEUE = "reservation.confirmed.notification.dead";
    public static final String ROUTING_KEY = "reservation.confirmed";

    @Bean
    DirectExchange reservationEventsExchange() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    DirectExchange reservationDeadExchange() {
        return new DirectExchange(DEAD_EXCHANGE, true, false);
    }

    @Bean
    Queue reservationNotificationQueue() {
        return QueueBuilder.durable(QUEUE)
                .deadLetterExchange(DEAD_EXCHANGE)
                .deadLetterRoutingKey(ROUTING_KEY)
                .build();
    }

    @Bean
    Queue reservationDeadQueue() {
        return QueueBuilder.durable(DEAD_QUEUE).build();
    }

    @Bean
    Binding reservationNotificationBinding(Queue reservationNotificationQueue,
                                           DirectExchange reservationEventsExchange) {
        return BindingBuilder.bind(reservationNotificationQueue)
                .to(reservationEventsExchange).with(ROUTING_KEY);
    }

    @Bean
    Binding reservationDeadBinding(Queue reservationDeadQueue,
                                   DirectExchange reservationDeadExchange) {
        return BindingBuilder.bind(reservationDeadQueue)
                .to(reservationDeadExchange).with(ROUTING_KEY);
    }
}
