package com.ceos.cgv.domain.notification.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationPropertiesTest {
    private static final NotificationProperties.Async POOL =
            new NotificationProperties.Async(2, 4, 100, Duration.ofSeconds(10));

    @Test
    void 발송_지연은_0이어도_되지만_음수이거나_없으면_거절한다() {
        assertThat(new NotificationProperties(Duration.ZERO, POOL, null).simulatedDelay()).isZero();
        assertThatThrownBy(() -> new NotificationProperties(Duration.ofMillis(-1), POOL, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationProperties(null, POOL, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NotificationProperties(Duration.ZERO, null, null))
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

    @Test
    void 전달_방식_속성이_없으면_async_이고_rabbitmq_는_소문자로도_바인딩된다() {
        assertThat(new NotificationProperties(Duration.ZERO, POOL, null).delivery())
                .isEqualTo(NotificationDeliveryMode.ASYNC);
        assertThat(bind(Map.of()).delivery()).isEqualTo(NotificationDeliveryMode.ASYNC);
        assertThat(bind(Map.of("cgv.notification.delivery", "rabbitmq")).delivery())
                .isEqualTo(NotificationDeliveryMode.RABBITMQ);
        assertThat(bind(Map.of("cgv.notification.delivery", "async")).delivery())
                .isEqualTo(NotificationDeliveryMode.ASYNC);
    }

    @Test
    void 알_수_없는_전달_방식은_기동할_때_바인딩에서_실패한다() {
        assertThatThrownBy(() -> bind(Map.of("cgv.notification.delivery", "kafka")))
                .isInstanceOf(RuntimeException.class);
    }

    private static NotificationProperties bind(Map<String, String> overrides) {
        Map<String, String> source = new java.util.HashMap<>(Map.of(
                "cgv.notification.simulated-delay", "1s",
                "cgv.notification.async.core-pool-size", "2",
                "cgv.notification.async.max-pool-size", "4",
                "cgv.notification.async.queue-capacity", "100",
                "cgv.notification.async.await-termination", "10s"));
        source.putAll(overrides);
        return new Binder(new MapConfigurationPropertySource(source))
                .bind("cgv.notification", NotificationProperties.class).get();
    }
}
