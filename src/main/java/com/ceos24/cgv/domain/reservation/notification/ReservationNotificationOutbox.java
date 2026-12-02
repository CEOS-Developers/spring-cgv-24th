package com.ceos24.cgv.domain.reservation.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.Instant;

@Getter
@Entity
@Table(name = "reservation_notification_outbox", indexes = @Index(
        name = "ix_reservation_notification_outbox_due", columnList = "published_at, next_attempt_at, reservation_id"))
class ReservationNotificationOutbox {

    @Id
    @Column(name = "reservation_id")
    private Long reservationId;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(nullable = false)
    private long attempts;

    @Column(name = "last_error", length = 100)
    private String lastError;

    protected ReservationNotificationOutbox() {
    }
}
