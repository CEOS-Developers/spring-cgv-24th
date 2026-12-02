package com.ceos24.cgv.domain.reservation.notification;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

interface ReservationNotificationOutboxRepository extends JpaRepository<ReservationNotificationOutbox, Long> {

    @Modifying
    @Transactional(propagation = Propagation.MANDATORY)
    @Query(value = """
            INSERT INTO reservation_notification_outbox (reservation_id, next_attempt_at, attempts)
            VALUES (:reservationId, :now, 0)
            """, nativeQuery = true)
    void enqueue(long reservationId, Instant now);

    @Transactional(readOnly = true)
    @Query("""
            SELECT event FROM ReservationNotificationOutbox event
            WHERE event.publishedAt IS NULL AND event.nextAttemptAt <= :now
            ORDER BY event.nextAttemptAt, event.reservationId
            """)
    List<ReservationNotificationOutbox> findDue(Instant now, Pageable page);

    @Modifying
    @Transactional
    @Query("""
            UPDATE ReservationNotificationOutbox event
            SET event.attempts = event.attempts + 1, event.nextAttemptAt = :leaseUntil
            WHERE event.reservationId = :reservationId AND event.attempts = :previousAttempt
              AND event.publishedAt IS NULL AND event.nextAttemptAt <= :now
            """)
    int claim(long reservationId, long previousAttempt, Instant now, Instant leaseUntil);

    @Modifying
    @Transactional
    @Query("""
            UPDATE ReservationNotificationOutbox event
            SET event.publishedAt = :now, event.lastError = NULL
            WHERE event.reservationId = :reservationId AND event.attempts = :attempt AND event.publishedAt IS NULL
            """)
    int markPublished(long reservationId, long attempt, Instant now);

    @Modifying
    @Transactional
    @Query("""
            UPDATE ReservationNotificationOutbox event
            SET event.nextAttemptAt = :retryAt, event.lastError = :error
            WHERE event.reservationId = :reservationId AND event.attempts = :attempt AND event.publishedAt IS NULL
            """)
    void recordFailure(long reservationId, long attempt, Instant retryAt, String error);
}
