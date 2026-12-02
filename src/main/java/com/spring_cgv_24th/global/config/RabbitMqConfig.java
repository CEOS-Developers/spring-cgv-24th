package com.spring_cgv_24th.global.config;

import com.spring_cgv_24th.domain.reservation.entity.Reservation;
import java.time.Duration;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
public class RabbitMqConfig {

    public static final String NOTIFICATION_QUEUE = "cgv.notifications";
    public static final String NOTIFICATION_EXCHANGE = "cgv.notifications.exchange";
    public static final String NOTIFICATION_ROUTING_KEY = "notification.requested";

    public static final String RESERVATION_EXPIRATION_ENABLED = "cgv.reservation.expiration.messaging-enabled";
    public static final String RESERVATION_EXPIRATION_QUEUE = "cgv.reservations.expiration";

    @Bean
    JacksonJsonMessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    @ConditionalOnProperty(name = "cgv.notification.mode", havingValue = "rabbitmq")
    Declarables notificationTopology() {
        var exchange = new DirectExchange(NOTIFICATION_EXCHANGE);
        var deadLetterExchange = new DirectExchange("cgv.notifications.dead.exchange");
        var queue = QueueBuilder.durable(NOTIFICATION_QUEUE)
                .deadLetterExchange(deadLetterExchange.getName())
                .deadLetterRoutingKey(NOTIFICATION_ROUTING_KEY)
                .build();
        var deadLetterQueue = QueueBuilder.durable("cgv.notifications.dead").build();
        return new Declarables(exchange, queue,
                BindingBuilder.bind(queue).to(exchange).with(NOTIFICATION_ROUTING_KEY),
                deadLetterExchange, deadLetterQueue,
                BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(NOTIFICATION_ROUTING_KEY));
    }

    // Consumer가 없는 큐에서 TTL이 지나면 기본 Exchange를 거쳐 만료 큐로 이동한다.
    @Bean
    @ConditionalOnProperty(RESERVATION_EXPIRATION_ENABLED)
    Queue reservationExpirationWaitQueue(Environment environment) {
        int ttl = Math.toIntExact(environment.getProperty(
                "cgv.reservation.expiration.delay", Duration.class, Reservation.PAYMENT_TIMEOUT).toMillis());
        // 큐의 TTL은 선언 후 바꿀 수 없으므로 이름에 포함해 값이 바뀌면 새 큐를 쓴다.
        return QueueBuilder.durable(RESERVATION_EXPIRATION_QUEUE + ".wait." + ttl)
                .ttl(ttl)
                .deadLetterExchange("")
                .deadLetterRoutingKey(RESERVATION_EXPIRATION_QUEUE)
                .build();
    }

    @Bean
    @ConditionalOnProperty(RESERVATION_EXPIRATION_ENABLED)
    Queue reservationExpirationQueue() {
        return QueueBuilder.durable(RESERVATION_EXPIRATION_QUEUE).build();
    }
}
