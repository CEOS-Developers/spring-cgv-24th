package com.ceos24.cgv.domain.reservation.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

interface ReservationNotificationRepository extends JpaRepository<ReservationNotification, Long> {

    @Modifying
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Query(value = """
            INSERT INTO reservation_notification (reservation_id, notification_type, created_at)
            VALUES (:reservationId, 'CONFIRMED', :createdAt)
            ON DUPLICATE KEY UPDATE id = id
            """, nativeQuery = true)
    void insertConfirmed(long reservationId, Instant createdAt);
}
