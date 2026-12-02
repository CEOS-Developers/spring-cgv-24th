package com.ceos.cgv.domain.notification.messaging;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import com.ceos.cgv.domain.notification.config.NotificationRabbitProperties;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 예매 확정 알림용 exchange, queue, dead letter 구성.
 * 빈으로 선언하면 RabbitAdmin 이 브로커에 처음 연결될 때 만든다. 이미 있으면 그대로 쓰며 인자가 다르면 선언이 실패한다.
 *
 * 큐는 classic durable 이다. quorum queue 의 복제 이점은 브로커가 여러 대일 때만 생기는데
 * 이 과제는 브로커 한 대를 가정하므로 쓰지 않았다. 여러 대로 운영한다면 quorum 으로 바꾸고 delivery-limit 도 함께 설계한다.
 */
@Configuration
@ConditionalOnRabbitmqDelivery
@EnableConfigurationProperties(NotificationRabbitProperties.class)
public class NotificationTopology {
    public static final String EXCHANGE = "cgv.notification";
    public static final String RESERVATION_CONFIRMED_ROUTING_KEY = "reservation.confirmed";
    public static final String RESERVATION_CONFIRMED_QUEUE = "cgv.notification.reservation-confirmed";

    public static final String DEAD_LETTER_EXCHANGE = "cgv.notification.dlx";
    public static final String DEAD_LETTER_ROUTING_KEY = "reservation.confirmed.dlq";
    public static final String DEAD_LETTER_QUEUE = "cgv.notification.reservation-confirmed.dlq";

    @Bean
    public DirectExchange notificationExchange() {
        return ExchangeBuilder.directExchange(EXCHANGE).durable(true).build();
    }

    @Bean
    public Queue reservationConfirmedQueue() {
        // 이 큐에서 거절(requeue=false)되거나 만료된 메시지는 DLX 로 간다. DLX 를 걸지 않으면 조용히 버려진다.
        return QueueBuilder.durable(RESERVATION_CONFIRMED_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(DEAD_LETTER_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding reservationConfirmedBinding() {
        return BindingBuilder.bind(reservationConfirmedQueue())
                .to(notificationExchange())
                .with(RESERVATION_CONFIRMED_ROUTING_KEY);
    }

    @Bean
    public DirectExchange notificationDeadLetterExchange() {
        return ExchangeBuilder.directExchange(DEAD_LETTER_EXCHANGE).durable(true).build();
    }

    @Bean
    public Queue reservationConfirmedDeadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Binding reservationConfirmedDeadLetterBinding() {
        return BindingBuilder.bind(reservationConfirmedDeadLetterQueue())
                .to(notificationDeadLetterExchange())
                .with(DEAD_LETTER_ROUTING_KEY);
    }

    /**
     * JSON 변환기를 빈으로 두면 Spring Boot 가 RabbitTemplate 과 리스너 컨테이너에 자동으로 연결한다.
     * 기본 변환기는 Java 직렬화라서 record 를 보낼 수 없고 다른 언어의 소비자가 읽을 수도 없다. Jackson 3 용 클래스를 쓴다.
     */
    @Bean
    public MessageConverter notificationMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
