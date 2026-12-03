package com.ceos24.cgv.domain.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationWriter {
    private final ReservationNotificationRepository repository;

    @Value("${notification.delay-ms:0}")
    private long delayMs;

    @Transactional
    public void write(NotificationEvent event) {
        if (repository.existsByEventId(event.eventId())) {
            return;
        }
        if (delayMs > 0) {
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("알림 작업이 중단되었습니다", e);
            }
        }
        repository.saveAndFlush(new ReservationNotification(event));
    }
}
