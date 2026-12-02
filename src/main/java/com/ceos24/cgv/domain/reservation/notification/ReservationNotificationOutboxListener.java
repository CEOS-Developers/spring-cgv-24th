package com.ceos24.cgv.domain.reservation.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "cgv.notification", name = "mode", havingValue = "stream")
class ReservationNotificationOutboxListener {

    private final ReservationNotificationOutboxRepository outbox;

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void beforeCommit(ReservationConfirmedEvent event) {
        outbox.enqueue(event.reservationId(), Instant.now());
    }
}
