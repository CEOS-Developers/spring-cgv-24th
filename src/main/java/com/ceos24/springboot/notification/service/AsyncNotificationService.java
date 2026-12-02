package com.ceos24.springboot.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@Profile("async-lab")
@RequiredArgsConstructor
public class AsyncNotificationService {

    private final NotificationService notificationService;

    @Async("notificationExecutor")
    public void createNotification(Long paymentId) {
        try {
            notificationService.createNotification(paymentId);
        } catch (Exception e) {
            log.error("[비동기 알림 실패] paymentId={}",
                    paymentId, e);
        }
    }
}