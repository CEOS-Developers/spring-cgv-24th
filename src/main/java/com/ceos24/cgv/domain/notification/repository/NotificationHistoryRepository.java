package com.ceos24.cgv.domain.notification.repository;

import com.ceos24.cgv.domain.notification.entity.NotificationHistory;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationHistoryRepository extends JpaRepository<NotificationHistory, Long> {

    Optional<NotificationHistory> findByPaymentId(Long paymentId);

    boolean existsByPaymentIdAndStatus(Long paymentId, NotificationHistory.Status status);
}
