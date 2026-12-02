package com.ceos.cgv.domain.notification.messaging;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import com.ceos.cgv.domain.notification.sender.NotificationSender;
import com.ceos.cgv.domain.notification.sender.ReservationConfirmedNotification;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 큐에서 예매 확정 알림 메시지를 받아 발송한다. 정상 종료하면 Spring 이 ack 하고 예외를 던지면 재시도 설정을 따른다.
 *
 * 컨슈머 동시성은 1로 고정한다. 단일 서버와 단일 큐를 가정하고, 한 번에 한 건씩 처리해 순서와 로그를 단순하게 유지한다.
 * 처리량이 필요해지면 concurrency 를 올리되 알림 순서가 바뀔 수 있다는 점을 함께 따져야 한다.
 * autoStartup 은 테스트가 컨슈머를 멈춘 채 메시지를 쌓아 보기 위한 스위치이며 운영 기본값은 true 다.
 */
@Component
@ConditionalOnRabbitmqDelivery
@RequiredArgsConstructor
public class ReservationNotificationConsumer {
    public static final String LISTENER_ID = "reservationNotificationConsumer";

    private final NotificationSender sender;

    @RabbitListener(id = LISTENER_ID, queues = NotificationTopology.RESERVATION_CONFIRMED_QUEUE, concurrency = "1",
            autoStartup = "${cgv.notification.consumer.auto-startup:true}")
    public void consume(ReservationNotificationMessage message) {
        sender.send(new ReservationConfirmedNotification(
                message.reservationId(), message.userId(), message.confirmedAt()));
    }
}
