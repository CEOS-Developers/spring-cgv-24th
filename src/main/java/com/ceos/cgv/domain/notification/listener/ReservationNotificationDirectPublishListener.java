package com.ceos.cgv.domain.notification.listener;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import com.ceos.cgv.domain.notification.config.NotificationAsyncConfig;
import com.ceos.cgv.domain.notification.messaging.ReservationNotificationMessage;
import com.ceos.cgv.domain.notification.messaging.ReservationNotificationPublisher;
import com.ceos.cgv.domain.reservation.event.ReservationConfirmedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

/**
 * 결제 승인 트랜잭션이 커밋된 뒤에 RabbitMQ 로 바로 발행하는 임시 트리거.
 * 커밋과 발행이 서로 다른 시스템에 대한 두 번의 쓰기라서, 커밋 직후 서버가 멈추거나 발행이 실패하면
 * 예매는 확정됐는데 알림은 영영 가지 않는다(이중 쓰기 문제). 실패는 로그만 남기고 유실된다.
 */
@Slf4j
@Component
@ConditionalOnRabbitmqDelivery
@RequiredArgsConstructor
public class ReservationNotificationDirectPublishListener {
    private final ReservationNotificationPublisher publisher;

    @Async(NotificationAsyncConfig.EXECUTOR_BEAN_NAME)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReservationConfirmed(ReservationConfirmedEvent event) {
        ReservationNotificationMessage message = ReservationNotificationMessage.builder()
                .eventId(UUID.randomUUID().toString())
                .reservationId(event.reservationId())
                .userId(event.userId())
                .confirmedAt(event.confirmedAt())
                .build();
        try {
            publisher.publish(message);
        } catch (RuntimeException exception) {
            log.atError()
                    .addKeyValue("event", "notification_publish_failed")
                    .addKeyValue("eventId", message.eventId())
                    .addKeyValue("reservationId", message.reservationId())
                    .addKeyValue("exception", exception.getClass().getName())
                    .log("Notification publish failed after commit and the message is lost");
        }
    }
}
