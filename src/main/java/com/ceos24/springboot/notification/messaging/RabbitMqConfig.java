package com.ceos24.springboot.notification.messaging;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("async-lab")
@ConditionalOnProperty(name = "cgv.notification.messaging", havingValue = "true")
public class RabbitMqConfig {
    public static final String QUEUE =
            "cgv.payment.notification";
    @Bean
    public Queue notificationQueue() {
        return QueueBuilder.durable(QUEUE).build();
    }
}