package com.ceos24.cgv.global.client;

import com.ceos24.cgv.global.config.NotificationProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

// 알림톡·문자 같은 외부 알림 API 자리. 실제 연동 대상이 없어 설정한 시간만큼 멈춰 느린 응답을 흉내 낸다.
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationClient {

    private final NotificationProperties properties;

    public void send(Long userId, String message) {
        long startedAt = System.currentTimeMillis();
        try {
            Thread.sleep(properties.delay());
        } catch (InterruptedException e) {
            // 종료 중 끊긴 것이다. 플래그를 되살려 풀이 스레드를 정리할 수 있게 한다.
            Thread.currentThread().interrupt();
            log.warn("[Notification] 발송 중단 userId={}", userId);
            return;
        }
        log.info("[Notification] 발송 완료 userId={} elapsedMs={} message={}",
                userId, System.currentTimeMillis() - startedAt, message);
    }
}
