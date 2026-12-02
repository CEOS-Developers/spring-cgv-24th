package com.ceos.cgv.domain.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * outbox 릴레이 설정. relay-enabled 와 relay-delay 는 스케줄러가 어노테이션에서 직접 읽는다.
 *
 * @param batchSize        한 번에 가져올 대기 행 수
 * @param maxAttempts      영구 성격의 발행 실패(라우팅 실패, 읽을 수 없는 payload)가 이 시도 횟수에 이르면 FAILED 로 두고
 *                         더 시도하지 않는다. 시도 횟수는 브로커 불가로 실패한 시도와 성공한 시도까지 모두 센다.
 *                         브로커 불가(연결 실패, confirm 타임아웃, nack)는 이 횟수로 포기하지 않고 maxBackoff 간격으로 계속 시도한다.
 * @param initialBackoff   첫 실패 뒤 대기 시간. 실패할 때마다 두 배로 늘어난다
 * @param maxBackoff       대기 시간의 상한
 * @param relayMaxDuration 릴레이 한 주기가 행을 발행하며 보낼 수 있는 시간. 행과 행 사이에서 확인하므로
 *                         마지막 행 하나의 발행(연결 대기와 confirm 대기)만큼은 넘을 수 있다
 */
@ConfigurationProperties(prefix = "cgv.notification.outbox")
public record NotificationOutboxProperties(
        @DefaultValue("50") int batchSize,
        @DefaultValue("10") int maxAttempts,
        @DefaultValue("1s") Duration initialBackoff,
        @DefaultValue("60s") Duration maxBackoff,
        @DefaultValue("10s") Duration relayMaxDuration) {
    public NotificationOutboxProperties {
        if (batchSize < 1 || maxAttempts < 1 || initialBackoff == null || initialBackoff.isNegative()
                || initialBackoff.isZero() || maxBackoff == null || maxBackoff.compareTo(initialBackoff) < 0
                || relayMaxDuration == null || relayMaxDuration.isNegative() || relayMaxDuration.isZero()) {
            throw new IllegalArgumentException(
                    "Outbox needs batchSize >= 1, maxAttempts >= 1, 0 < initialBackoff <= maxBackoff and relayMaxDuration > 0");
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
