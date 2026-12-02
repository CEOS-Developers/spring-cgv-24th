package com.ceos.cgv.domain.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "cgv.notification")
public record NotificationProperties(Duration simulatedDelay, Async async, NotificationDeliveryMode delivery) {
    public NotificationProperties {
        if (simulatedDelay == null || simulatedDelay.isNegative() || async == null) {
            throw new IllegalArgumentException("Notification settings must be configured and not negative");
        }
        // 속성이 없으면 브로커가 필요 없는 async 로 동작한다.
        delivery = delivery == null ? NotificationDeliveryMode.DEFAULT : delivery;
    }

    /** 알림 전용 스레드 풀 설정. */
    public record Async(int corePoolSize, int maxPoolSize, int queueCapacity, Duration awaitTermination) {
        public Async {
            if (corePoolSize < 1 || maxPoolSize < corePoolSize || queueCapacity < 0
                    || awaitTermination == null || awaitTermination.isNegative()) {
                throw new IllegalArgumentException(
                        "Notification async pool needs core >= 1, max >= core, queue >= 0 and non-negative await");
            }
        }
    }
}
