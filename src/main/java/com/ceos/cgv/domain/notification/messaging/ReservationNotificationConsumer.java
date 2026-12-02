package com.ceos.cgv.domain.notification.messaging;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import com.ceos.cgv.domain.notification.delivery.NotificationDeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 큐에서 예매 확정 알림 메시지를 받아 중복 확인 뒤 발송한다. 정상 종료하면 Spring 이 ack 하고 예외를 던지면 재시도 설정을 따른다.
 * 재시도를 모두 쓰면 NotificationDeadLetterConfig 의 복구기가 dead letter 큐로 옮긴다.
 *
 * 컨슈머 동시성은 1로 고정한다. 단일 서버와 단일 큐를 가정하고, 한 번에 한 건씩 처리해 순서와 로그를 단순하게 유지한다.
 * 처리량이 필요해지면 concurrency 를 올리되 알림 순서가 바뀔 수 있다는 점을 함께 따져야 한다.
 *
 * 스위치가 둘이다. cgv.notification.consumer.enabled=false 는 이 빈을 아예 만들지 않아 발행만 하는 인스턴스를 만든다(기본 true).
 * cgv.notification.consumer.auto-startup=false 는 컨슈머를 만들되 기동 때 시작하지 않아 메시지를 큐에 쌓아 두고
 * 나중에 직접 시작해 볼 때 쓴다(기본 true). 컨텍스트에 start() 가 다시 호출되면 auto-startup 과 무관하게 시작된다.
 */
@Component
@ConditionalOnRabbitmqDelivery
@ConditionalOnProperty(prefix = "cgv.notification.consumer", name = "enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class ReservationNotificationConsumer {
    public static final String LISTENER_ID = "reservationNotificationConsumer";

    private final NotificationDeliveryService deliveryService;

    @RabbitListener(id = LISTENER_ID, queues = NotificationTopology.RESERVATION_CONFIRMED_QUEUE, concurrency = "1",
            autoStartup = "${cgv.notification.consumer.auto-startup:true}")
    public void consume(ReservationNotificationMessage message) {
        deliveryService.deliver(message);
    }
}
