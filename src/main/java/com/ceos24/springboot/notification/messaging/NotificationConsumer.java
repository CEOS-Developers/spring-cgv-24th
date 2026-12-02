package com.ceos24.springboot.notification.messaging;

import com.ceos24.springboot.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("async-lab")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "cgv.notification.messaging", havingValue = "true")
public class NotificationConsumer {

    private final NotificationService notificationService;

    @RabbitListener(queues = RabbitMqConfig.QUEUE)
    public void consume(String message) {
        Long paymentId = Long.valueOf(message);
        log.info("[메시지 소비] paymentId={}, thread={}",
                paymentId,
                Thread.currentThread().getName());

        notificationService.createNotification(paymentId);
        log.info("[메시지 처리 완료] paymentId={}", paymentId);
    }
}