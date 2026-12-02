package com.ceos.cgv.domain.notification.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationPropertiesTest {
    private static final NotificationProperties.Async POOL =
            new NotificationProperties.Async(2, 4, 100, Duration.ofSeconds(10));

    @Test
    void 발송_지연은_0이어도_되지만_음수이거나_없으면_거절한다() {
        assertThat(new NotificationProperties(Duration.ZERO, POOL).simulatedDelay()).isZero();
        assertThatThrownBy(() -> new NotificationProperties(Duration.ofMillis(-1), POOL))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationProperties(null, POOL))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationProperties(Duration.ZERO, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 스레드_풀은_core_1_이상_max는_core_이상_큐와_종료_대기는_0_이상이어야_한다() {
        assertThatCode(() -> new NotificationProperties.Async(1, 1, 0, Duration.ZERO)).doesNotThrowAnyException();
        assertThatThrownBy(() -> new NotificationProperties.Async(0, 4, 100, Duration.ofSeconds(10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationProperties.Async(3, 2, 100, Duration.ofSeconds(10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationProperties.Async(2, 4, -1, Duration.ofSeconds(10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationProperties.Async(2, 4, 100, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationProperties.Async(2, 4, 100, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
