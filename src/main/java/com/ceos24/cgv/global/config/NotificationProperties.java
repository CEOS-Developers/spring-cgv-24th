package com.ceos24.cgv.global.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * @param delay 알림 외부 API가 없어 응답 지연을 흉내 내는 시간. 테스트는 0으로 둔다.
 */
@Validated
@ConfigurationProperties("notification")
public record NotificationProperties(
        @NotNull Duration delay,
        @PositiveOrZero int corePoolSize,
        @PositiveOrZero int maxPoolSize,
        @PositiveOrZero int queueCapacity
) {
}
