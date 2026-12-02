package com.ceos.cgv.domain.notification.delivery;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationDeliveryRepository extends JpaRepository<NotificationDelivery, Long> {
    boolean existsByEventId(String eventId);
}
