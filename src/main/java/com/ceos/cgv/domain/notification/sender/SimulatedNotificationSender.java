package com.ceos.cgv.domain.notification.sender;

import com.ceos.cgv.domain.notification.config.NotificationProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** 느린 외부 알림 API를 Thread.sleep으로 흉내 낸다. 실제 알림은 보내지 않는다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class SimulatedNotificationSender implements NotificationSender {
    private final NotificationProperties properties;

    @Override
    public void send(ReservationConfirmedNotification notification) {
        long startedNanos = System.nanoTime();
        Duration delay = properties.simulatedDelay();
        if (!delay.isZero()) {
            try {
                Thread.sleep(delay);
            } catch (InterruptedException exception) {
                // 종료 중 중단된 발송은 성공으로 기록하지 않고 인터럽트 상태를 되돌린다.
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Notification send was interrupted", exception);
            }
        }
        log.atInfo()
                .addKeyValue("event", "notification_sent")
                .addKeyValue("reservationId", notification.reservationId())
                .addKeyValue("userId", notification.userId())
                .addKeyValue("thread", Thread.currentThread().getName())
                .addKeyValue("elapsedMs", Duration.ofNanos(System.nanoTime() - startedNanos).toMillis())
                .log("Reservation confirmed notification sent");
    }
}
