package com.ceos.cgv.domain.notification.outbox.relay;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import com.ceos.cgv.domain.notification.config.NotificationOutboxProperties;
import com.ceos.cgv.domain.notification.outbox.NotificationOutbox;
import com.ceos.cgv.domain.notification.outbox.NotificationOutboxRepository;
import com.ceos.cgv.domain.notification.outbox.NotificationOutboxStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * 발행 결과를 행마다 짧은 트랜잭션으로 기록한다.
 * 릴레이가 브로커를 기다리는 동안 DB 트랜잭션과 커넥션을 붙잡지 않도록 릴레이와 다른 빈으로 나눴다.
 */
@Slf4j
@Component
@ConditionalOnRabbitmqDelivery
@RequiredArgsConstructor
public class NotificationOutboxRecorder {
    private final NotificationOutboxRepository repository;
    private final NotificationOutboxProperties properties;
    private final Clock clock;

    @Transactional
    public void recordPublished(Long outboxId) {
        NotificationOutbox row = repository.findById(outboxId).orElseThrow();
        if (row.getStatus() != NotificationOutboxStatus.PENDING) {
            return;
        }
        row.markPublished(clock.instant());
    }

    @Transactional
    public void recordFailure(Long outboxId, RuntimeException cause) {
        NotificationOutbox row = repository.findById(outboxId).orElseThrow();
        if (row.getStatus() != NotificationOutboxStatus.PENDING) {
            return;
        }
        int attempts = row.getAttemptCount() + 1;
        String error = cause.getClass().getSimpleName() + ": " + cause.getMessage();
        if (attempts >= properties.maxAttempts()) {
            row.giveUp(error);
            log.atError()
                    .addKeyValue("event", "notification_outbox_failed")
                    .addKeyValue("eventId", row.getEventId())
                    .addKeyValue("reservationId", row.getReservationId())
                    .addKeyValue("attempts", row.getAttemptCount())
                    .addKeyValue("exception", cause.getClass().getName())
                    .log("Notification outbox event gave up after the last attempt and needs manual recovery");
            return;
        }
        Instant nextAttemptAt = clock.instant().plus(properties.backoffAfter(attempts));
        row.retryLater(error, nextAttemptAt);
        log.atWarn()
                .addKeyValue("event", "notification_outbox_retry_scheduled")
                .addKeyValue("eventId", row.getEventId())
                .addKeyValue("reservationId", row.getReservationId())
                .addKeyValue("attempts", row.getAttemptCount())
                .addKeyValue("nextAttemptAt", nextAttemptAt)
                .addKeyValue("exception", cause.getClass().getName())
                .log("Notification outbox publish failed and will be retried");
    }
}
