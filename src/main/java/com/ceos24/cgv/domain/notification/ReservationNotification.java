package com.ceos24.cgv.domain.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "reservation_notifications", uniqueConstraints =
        @UniqueConstraint(name = "uk_notification_event_id", columnNames = "event_id"))
public class ReservationNotification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 100)
    private String eventId;

    @Column(name = "order_id", nullable = false, length = 64)
    private String orderId;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    public ReservationNotification(NotificationEvent event) {
        this.eventId = event.eventId();
        this.orderId = event.orderId();
        this.completedAt = Instant.now();
    }
}
