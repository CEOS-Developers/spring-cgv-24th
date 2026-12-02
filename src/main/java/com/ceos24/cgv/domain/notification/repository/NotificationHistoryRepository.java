package com.ceos24.cgv.domain.notification.repository;

import com.ceos24.cgv.domain.notification.entity.NotificationHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface NotificationHistoryRepository extends JpaRepository<NotificationHistory, Long> {

	// 이미 기록이 있으면 0을 반환한다. 같은 결제를 동시에 처리하면 먼저 넣은 트랜잭션이 끝날 때까지 유니크 키에서 대기한다
	@Modifying
	@Query(value = "INSERT IGNORE INTO notification_history (payment_id, processed_at) VALUES (:paymentId, :processedAt)",
			nativeQuery = true)
	int insertIfAbsent(@Param("paymentId") Long paymentId, @Param("processedAt") Instant processedAt);

	long countByPaymentId(Long paymentId);
}
