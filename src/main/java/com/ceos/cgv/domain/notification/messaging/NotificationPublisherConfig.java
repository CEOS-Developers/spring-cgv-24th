package com.ceos.cgv.domain.notification.messaging;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.amqp.autoconfigure.RabbitTemplateCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 라우팅에 실패해 돌아온 메시지를 받는 콜백을 RabbitTemplate 에 한 번만 등록한다.
 * confirm 의 ack 는 "브로커가 받았다"는 뜻일 뿐 큐에 들어갔다는 뜻이 아니다. 맞는 큐가 없으면 ack 와 함께 return 이 온다.
 * 돌아온 메시지는 CorrelationData 에도 채워지므로 발행자가 그것을 보고 실패로 판단한다.
 */
@Slf4j
@Configuration
@ConditionalOnRabbitmqDelivery
public class NotificationPublisherConfig {
    @Bean
    public RabbitTemplateCustomizer notificationReturnsCallback() {
        return template -> template.setReturnsCallback(returned -> log.atError()
                .addKeyValue("event", "notification_unroutable")
                .addKeyValue("eventId", returned.getMessage().getMessageProperties().getMessageId())
                .addKeyValue("exchange", returned.getExchange())
                .addKeyValue("routingKey", returned.getRoutingKey())
                .addKeyValue("replyText", returned.getReplyText())
                .log("Notification message was returned by the broker because no queue matched"));
    }
}
