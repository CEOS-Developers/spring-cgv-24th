package com.ceos24.cgv.domain.reservation.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "cgv.notification", name = "mode", havingValue = "async", matchIfMissing = true)
class ReservationNotificationAsyncDispatcher {

    private final ReservationNotificationService notifications;

    @Async("reservationNotificationExecutor")
    public void submit(ReservationConfirmedEvent event) {
        notifications.generate(event);
    }
}
