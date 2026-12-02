package com.ceos.cgv.domain.notification.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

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
}
