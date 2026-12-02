package com.ceos24.springboot.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@Profile("async-lab")
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationStore notificationStore;

    public void createNotification(Long paymentId) {

        long start = System.nanoTime();

        log.info("[알림 처리 시작] paymentId={}, thread={}",
                paymentId,
                Thread.currentThread().getName());

        try {
            // 외부 알림 서비스 호출 지연을 가정
            Thread.sleep(3000);

            notificationStore.save(paymentId);

            log.info("[알림 처리 종료] paymentId={}, elapsed={}ms",
                    paymentId,
                    (System.nanoTime() - start) / 1_000_000);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("알림 작업 중단", e);
        }
    }
}