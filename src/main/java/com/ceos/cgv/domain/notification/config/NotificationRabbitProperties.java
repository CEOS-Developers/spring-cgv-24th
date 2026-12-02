package com.ceos.cgv.domain.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/** rabbitmq 전달 방식에서만 쓰는 발행 설정. */
@ConfigurationProperties(prefix = "cgv.notification.rabbitmq")
public record NotificationRabbitProperties(@DefaultValue("5s") Duration confirmTimeout) {
    public NotificationRabbitProperties {
        if (confirmTimeout == null || confirmTimeout.isZero() || confirmTimeout.isNegative()) {
            throw new IllegalArgumentException("Publisher confirm timeout must be positive");
        }
    }
}
