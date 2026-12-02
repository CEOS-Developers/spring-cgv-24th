package com.ceos24.cgv.domain.reservation.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
class ReservationNotificationService {

    private final ReservationNotificationRepository notifications;

    @Value("${cgv.notification.simulated-delay:0ms}")
    private Duration simulatedDelay;

    public void generate(ReservationConfirmedEvent event) {
        log.debug("Generating reservation notification reservationId={}", event.reservationId());
        try {
            if (simulatedDelay.isPositive()) {
                Thread.sleep(simulatedDelay);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Reservation notification interrupted", exception);
        }
        notifications.insertConfirmed(event.reservationId(), Instant.now());
        log.info("Reservation notification stored reservationId={} thread={}",
                event.reservationId(), Thread.currentThread().getName());
    }
}
