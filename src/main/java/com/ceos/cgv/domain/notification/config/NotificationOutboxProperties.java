package com.ceos.cgv.domain.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * outbox 릴레이 설정. relay-enabled 와 relay-delay 는 스케줄러가 어노테이션에서 직접 읽는다.
 *
 * @param batchSize      한 번에 가져올 대기 행 수
 * @param maxAttempts    이 횟수만큼 발행에 실패하면 FAILED 로 두고 더 시도하지 않는다
 * @param initialBackoff 첫 실패 뒤 대기 시간. 실패할 때마다 두 배로 늘어난다
 * @param maxBackoff     대기 시간의 상한
 */
@ConfigurationProperties(prefix = "cgv.notification.outbox")
public record NotificationOutboxProperties(
        @DefaultValue("50") int batchSize,
        @DefaultValue("10") int maxAttempts,
        @DefaultValue("1s") Duration initialBackoff,
        @DefaultValue("60s") Duration maxBackoff) {
    public NotificationOutboxProperties {
        if (batchSize < 1 || maxAttempts < 1 || initialBackoff == null || initialBackoff.isNegative()
                || initialBackoff.isZero() || maxBackoff == null || maxBackoff.compareTo(initialBackoff) < 0) {
            throw new IllegalArgumentException(
                    "Outbox needs batchSize >= 1, maxAttempts >= 1 and 0 < initialBackoff <= maxBackoff");
        }
    }

    /** failures 번째 실패 뒤 기다릴 시간. initialBackoff 에서 시작해 두 배씩 늘고 maxBackoff 에서 멈춘다. */
    public Duration backoffAfter(int failures) {
        Duration backoff = initialBackoff;
        for (int i = 1; i < failures && backoff.compareTo(maxBackoff) < 0; i++) {
            backoff = backoff.multipliedBy(2);
        }
        return backoff.compareTo(maxBackoff) > 0 ? maxBackoff : backoff;
    }
}
