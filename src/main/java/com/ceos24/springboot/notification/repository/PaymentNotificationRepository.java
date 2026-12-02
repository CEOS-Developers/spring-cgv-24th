package com.ceos24.springboot.notification.repository;

import com.ceos24.springboot.notification.domain.PaymentNotification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentNotificationRepository
        extends JpaRepository<PaymentNotification, Long> {
}