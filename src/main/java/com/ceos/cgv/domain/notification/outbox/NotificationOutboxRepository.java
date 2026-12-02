package com.ceos.cgv.domain.notification.outbox;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface NotificationOutboxRepository extends JpaRepository<NotificationOutbox, Long> {
    /** 발행 시각이 된 대기 행을 오래된 순서(id 순)로 가져온다. */
    List<NotificationOutbox> findByStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(
            NotificationOutboxStatus status, Instant now, Pageable pageable);

    Optional<NotificationOutbox> findByEventId(String eventId);
}
