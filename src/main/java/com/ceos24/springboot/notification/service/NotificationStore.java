package com.ceos24.springboot.notification.service;

import com.ceos24.springboot.notification.domain.PaymentNotification;
import com.ceos24.springboot.notification.repository.PaymentNotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("async-lab")
@RequiredArgsConstructor
public class NotificationStore {

    private final PaymentNotificationRepository notificationRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void save(Long paymentId) {

        PaymentNotification notification =
                new PaymentNotification(paymentId, "결제가 완료되었습니다."
                );

        notificationRepository.save(notification);
    }
}