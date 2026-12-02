package com.ceos24.cgv.domain.reservation.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
class LocalReservationNotificationListener {

    @Component
    @ConditionalOnProperty(prefix = "cgv.notification", name = "mode", havingValue = "sync")
    record Sync(ReservationNotificationService notifications) {

        @TransactionalEventListener
        public void afterCommit(ReservationConfirmedEvent event) {
            try {
                notifications.generate(event);
            } catch (RuntimeException exception) {
                log.error("Reservation notification failed reservationId={}", event.reservationId(), exception);
            }
        }
    }

    @Component
    @ConditionalOnProperty(prefix = "cgv.notification", name = "mode", havingValue = "async", matchIfMissing = true)
    record Async(ReservationNotificationAsyncDispatcher dispatcher) {

        @TransactionalEventListener
        public void afterCommit(ReservationConfirmedEvent event) {
            try {
                dispatcher.submit(event);
            } catch (TaskRejectedException exception) {
                log.error("Reservation notification queue full reservationId={}", event.reservationId(), exception);
            }
        }
    }
}
