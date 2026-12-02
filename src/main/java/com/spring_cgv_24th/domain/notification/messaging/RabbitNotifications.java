package com.spring_cgv_24th.domain.notification.messaging;

import com.spring_cgv_24th.domain.notification.event.NotificationEvent;
import com.spring_cgv_24th.domain.notification.service.NotificationService;
import com.spring_cgv_24th.global.config.RabbitMqConfig;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "cgv.notification.mode", havingValue = "rabbitmq")
public class RabbitNotifications {

    public static final String CONSUMER_ID = "cgvNotificationConsumer";

    private final RabbitTemplate template;
    private final NotificationService notifications;

    @Async("notificationExecutor")
    public void publishAsync(NotificationEvent event) {
        try {
            publish(event);
        } catch (RuntimeException error) {
            log.error("RabbitMQ 알림 발행 실패 eventId={}", event.eventId(), error);
        }
    }

    @RabbitListener(id = CONSUMER_ID, queues = RabbitMqConfig.NOTIFICATION_QUEUE,
            autoStartup = "${cgv.notification.consumer-enabled:true}")
    public void consume(NotificationEvent event) {
        notifications.process(event);
    }

    private void publish(NotificationEvent event) {
        var correlation = new CorrelationData();
        template.convertAndSend(RabbitMqConfig.NOTIFICATION_EXCHANGE, RabbitMqConfig.NOTIFICATION_ROUTING_KEY,
                event, message -> {
                    var properties = message.getMessageProperties();
                    properties.setMessageId(event.eventId());
                    properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    return message;
                }, correlation);

        correlation.getFuture().orTimeout(5, TimeUnit.SECONDS).whenComplete((confirm, error) -> {
            if (error != null) {
                log.error("RabbitMQ 발행 확인 실패 eventId={}", event.eventId(), error);
            } else if (correlation.getReturned() != null) {
                log.error("RabbitMQ 라우팅 실패 eventId={} reason={}", event.eventId(),
                        correlation.getReturned().getReplyText());
            } else if (!confirm.ack()) {
                log.error("RabbitMQ 발행 거절 eventId={} reason={}", event.eventId(), confirm.reason());
            } else {
                log.info("RabbitMQ 발행 확인 eventId={}", event.eventId());
            }
        });
    }
}
