package com.ceos24.cgv.global.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.amqp.autoconfigure.RabbitTemplateCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// 운영(EC2 1GB)에는 브로커가 없다. notification.transport=direct면 이 설정이 빠지고 알림을 알림 풀에서 바로 보낸다.
@Slf4j
@Configuration
@ConditionalOnProperty(name = "notification.transport", havingValue = "rabbitmq", matchIfMissing = true)
public class RabbitConfig {

    public static final String NOTIFICATION_EXCHANGE = "cgv.notification";
    public static final String RESERVATION_CONFIRMED_KEY = "reservation.confirmed";
    public static final String RESERVATION_TICKET_QUEUE = "notification.reservation-ticket";
    public static final String RESERVATION_TICKET_DLQ = RESERVATION_TICKET_QUEUE + ".dlq";
    private static final String NOTIFICATION_DLX = "cgv.notification.dlx";

    @Bean
    public DirectExchange notificationExchange() {
        return new DirectExchange(NOTIFICATION_EXCHANGE);
    }

    // 재시도를 다 써도 실패한 메시지를 버리지 않고 DLQ로 옮긴다. 원인을 고친 뒤 다시 보낼 수 있다.
    @Bean
    public Queue reservationTicketQueue() {
        return QueueBuilder.durable(RESERVATION_TICKET_QUEUE)
                .deadLetterExchange(NOTIFICATION_DLX)
                .deadLetterRoutingKey(RESERVATION_CONFIRMED_KEY)
                .build();
    }

    @Bean
    public Binding reservationTicketBinding() {
        return BindingBuilder.bind(reservationTicketQueue()).to(notificationExchange()).with(RESERVATION_CONFIRMED_KEY);
    }

    @Bean
    public DirectExchange notificationDeadLetterExchange() {
        return new DirectExchange(NOTIFICATION_DLX);
    }

    @Bean
    public Queue reservationTicketDeadLetterQueue() {
        return QueueBuilder.durable(RESERVATION_TICKET_DLQ).build();
    }

    @Bean
    public Binding reservationTicketDeadLetterBinding() {
        return BindingBuilder.bind(reservationTicketDeadLetterQueue()).to(notificationDeadLetterExchange())
                .with(RESERVATION_CONFIRMED_KEY);
    }

    // 메시지 헤더의 타입 이름으로 역직렬화할 클래스를 고르므로, 믿을 패키지를 메시지 DTO로 좁힌다.
    @Bean
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter("com.ceos24.cgv.domain.reservation.dto");
    }

    // 브로커가 받았지만 묶인 큐가 없어 버린 메시지는 confirm으로는 성공처럼 보인다. 되돌아온 메시지를 로그로 남긴다.
    // 발행은 소비자와 다른 연결을 쓴다. 같은 연결 팩토리를 쓰면 브로커가 죽었을 때 소비자의 재연결 시도가
    // 연결 생성 잠금을 쥐고 있어, 발행이 그 시도가 끝날 때까지 기다린다(실측 약 60초).
    @Bean
    public RabbitTemplateCustomizer notificationTemplateCustomizer() {
        return template -> {
            template.setUsePublisherConnection(true);
            template.setReturnsCallback(returned -> log.error(
                    "[Messaging] 라우팅 실패로 반송 exchange={} routingKey={} reply={}",
                    returned.getExchange(), returned.getRoutingKey(), returned.getReplyText()));
        };
    }
}
