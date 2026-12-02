package com.ceos24.cgv.domain.reservation.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "cgv.notification", name = "mode", havingValue = "stream")
class ReservationNotificationOutboxRelay {

    private final ReservationNotificationOutboxRepository outbox;
    private final ReservationNotificationStream stream;

    @Value("${cgv.notification.stream.batch-size:16}")
    private int batchSize;

    @Value("${cgv.notification.stream.relay-lease:30s}")
    private Duration lease;

    @Value("${cgv.notification.stream.publish-retry-delay:5s}")
    private Duration retryDelay;

    void publishDue() {
        for (var event : outbox.findDue(Instant.now(), PageRequest.of(0, batchSize))) {
            publish(event);
        }
    }

    private void publish(ReservationNotificationOutbox event) {
        long reservationId = event.getReservationId();
        long attempt = event.getAttempts() + 1;
        Instant now = Instant.now();
        if (outbox.claim(reservationId, event.getAttempts(), now, now.plus(lease)) == 0) {
            return;
        }

        try {
            var messageId = stream.append(reservationId);
            if (outbox.markPublished(reservationId, attempt, Instant.now()) == 1) {
                log.info("Reservation notification published reservationId={} messageId={} attempt={}",
                        reservationId, messageId, attempt);
            }
        } catch (RuntimeException exception) {
            log.warn("Reservation notification publish failed reservationId={} attempt={}", reservationId, attempt, exception);
            outbox.recordFailure(reservationId, attempt, Instant.now().plus(retryDelay), exception.getClass().getSimpleName());
        }
    }
}
