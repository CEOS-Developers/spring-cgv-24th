package com.ceos24.springboot.notification.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("async-lab")
@RequiredArgsConstructor
public class NotificationStore {

    private final JdbcTemplate jdbcTemplate;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void save(Long paymentId) {
        jdbcTemplate.update("""
                INSERT INTO payment_notification
                    (payment_id, message, created_at)
                VALUES (?, ?, NOW(6))
                ON DUPLICATE KEY UPDATE
                    payment_id = payment_id
                """,
                paymentId,
                "결제가 완료되었습니다."
        );
    }
}