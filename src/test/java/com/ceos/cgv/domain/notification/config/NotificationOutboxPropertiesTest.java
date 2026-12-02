package com.ceos.cgv.domain.notification.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationOutboxPropertiesTest {
    private static final NotificationOutboxProperties DEFAULTS =
            new NotificationOutboxProperties(50, 10, Duration.ofSeconds(1), Duration.ofSeconds(60), Duration.ofSeconds(10));

    @Test
    void 실패할_때마다_대기_시간이_두_배로_늘고_상한에서_멈춘다() {
        assertThat(DEFAULTS.backoffAfter(1)).isEqualTo(Duration.ofSeconds(1));
        assertThat(DEFAULTS.backoffAfter(2)).isEqualTo(Duration.ofSeconds(2));
        assertThat(DEFAULTS.backoffAfter(3)).isEqualTo(Duration.ofSeconds(4));
        assertThat(DEFAULTS.backoffAfter(6)).isEqualTo(Duration.ofSeconds(32));
        assertThat(DEFAULTS.backoffAfter(7)).isEqualTo(Duration.ofSeconds(60));
        assertThat(DEFAULTS.backoffAfter(9)).isEqualTo(Duration.ofSeconds(60));
        assertThat(DEFAULTS.backoffAfter(1_000)).isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    void 배치_크기와_최대_시도_횟수는_1_이상이고_백오프는_0보다_크며_상한보다_작거나_같아야_한다() {
        assertThatThrownBy(() -> new NotificationOutboxProperties(0, 10, Duration.ofSeconds(1), Duration.ofSeconds(60), Duration.ofSeconds(10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationOutboxProperties(50, 0, Duration.ofSeconds(1), Duration.ofSeconds(60), Duration.ofSeconds(10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationOutboxProperties(50, 10, Duration.ZERO, Duration.ofSeconds(60), Duration.ofSeconds(10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationOutboxProperties(50, 10, Duration.ofSeconds(2), Duration.ofSeconds(1), Duration.ofSeconds(10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationOutboxProperties(50, 10, null, Duration.ofSeconds(1), Duration.ofSeconds(10)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 릴레이_처리_시간_상한은_0보다_커야_한다() {
        assertThatThrownBy(() -> new NotificationOutboxProperties(50, 10, Duration.ofSeconds(1), Duration.ofSeconds(60), Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationOutboxProperties(50, 10, Duration.ofSeconds(1), Duration.ofSeconds(60), Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationOutboxProperties(50, 10, Duration.ofSeconds(1), Duration.ofSeconds(60), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new NotificationOutboxProperties(50, 10, Duration.ofSeconds(1), Duration.ofSeconds(60), Duration.ofMillis(1))
                .relayMaxDuration()).isEqualTo(Duration.ofMillis(1));
    }

    @Test
    void 릴레이_처리_시간_상한은_기본_10초이고_relay_max_duration_으로_바꾼다() {
        assertThat(bind(Map.of()).relayMaxDuration()).isEqualTo(Duration.ofSeconds(10));
        assertThat(bind(Map.of("cgv.notification.outbox.relay-max-duration", "3s")).relayMaxDuration())
                .isEqualTo(Duration.ofSeconds(3));
        assertThatThrownBy(() -> bind(Map.of("cgv.notification.outbox.relay-max-duration", "0s")))
                .isInstanceOf(RuntimeException.class);
    }

    private static NotificationOutboxProperties bind(Map<String, String> source) {
        return new Binder(new MapConfigurationPropertySource(source))
                .bindOrCreate("cgv.notification.outbox", NotificationOutboxProperties.class);
    }
}
