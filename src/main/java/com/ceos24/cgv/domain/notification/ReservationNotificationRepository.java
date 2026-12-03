package com.ceos24.cgv.domain.notification;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationNotificationRepository extends JpaRepository<ReservationNotification, Long> {
    boolean existsByEventId(String eventId);
    long countByEventId(String eventId);
}
