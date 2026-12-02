package com.ceos.cgv.domain.notification.outbox.relay;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import com.ceos.cgv.domain.notification.config.NotificationOutboxProperties;
import com.ceos.cgv.domain.notification.messaging.NotificationPublishFailure;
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

    /**
     * 발행 실패를 기록한다. 시도 횟수는 실패의 성격과 상관없이 올린다.
     * 영구 성격의 실패만 시도 횟수가 maxAttempts 에 이르면 FAILED 로 둔다. 브로커 불가는 몇 번을 실패해도 PENDING 으로 두고
     * 상한이 있는 백오프로 다시 시도하므로, 브로커가 오래 내려가 있어도 행이 포기되지 않는다.
     * 영구 실패를 만났을 때 이미 시도 횟수가 많이 쌓여 있으면(오래 이어진 장애 뒤) 그 자리에서 바로 FAILED 가 될 수 있다.
     */
    @Transactional
    public void recordFailure(Long outboxId, RuntimeException cause) {
        NotificationOutbox row = repository.findById(outboxId).orElseThrow();
        if (row.getStatus() != NotificationOutboxStatus.PENDING) {
            return;
        }
        NotificationPublishFailure failure = NotificationPublishFailure.classify(cause);
        int attempts = row.getAttemptCount() + 1;
        String error = failure + " " + cause.getClass().getSimpleName() + ": " + cause.getMessage();
        if (failure == NotificationPublishFailure.PERMANENT && attempts >= properties.maxAttempts()) {
            row.giveUp(error);
            log.atError()
                    .addKeyValue("event", "notification_outbox_failed")
                    .addKeyValue("eventId", row.getEventId())
                    .addKeyValue("reservationId", row.getReservationId())
                    .addKeyValue("attempts", row.getAttemptCount())
                    .addKeyValue("failure", failure)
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
                .addKeyValue("failure", failure)
                .addKeyValue("nextAttemptAt", nextAttemptAt)
                .addKeyValue("exception", cause.getClass().getName())
                .log("Notification outbox publish failed and will be retried");
    }
}
