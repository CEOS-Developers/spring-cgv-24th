package com.ceos24.cgv.domain.reservation.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(name = "reservation_notification", uniqueConstraints = @UniqueConstraint(
        name = "uk_reservation_notification_type", columnNames = {"reservation_id", "notification_type"}))
class ReservationNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_id", nullable = false)
    private long reservationId;

    @Column(name = "notification_type", length = 32, nullable = false)
    private String type;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ReservationNotification() {
    }
}
