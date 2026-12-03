package com.ceos24.cgv.domain.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(prefix = "notification", name = "transport", havingValue = "rabbit")
public class RabbitNotificationConsumer {
    private final NotificationWriter writer;
    private final ReservationNotificationRepository repository;

    @RabbitListener(id = "reservationNotificationListener",
            queues = RabbitNotificationConfig.QUEUE,
            autoStartup = "${notification.consumer-enabled:true}")
    public void consume(String orderId) {
        NotificationEvent event = NotificationEvent.confirmed(orderId);
        try {
            writer.write(event);
            log.info("notification consumed eventId={}", event.eventId());
        } catch (DataIntegrityViolationException e) {
            // Concurrent redelivery can race past existsByEventId; only a known duplicate is safe to ack.
            if (!repository.existsByEventId(event.eventId())) {
                throw e;
            }
            log.info("notification already consumed eventId={}", event.eventId());
        }
    }
}
