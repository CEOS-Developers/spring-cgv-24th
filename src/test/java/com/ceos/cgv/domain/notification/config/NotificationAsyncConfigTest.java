package com.ceos.cgv.domain.notification.config;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import com.ceos.cgv.domain.notification.listener.ReservationNotificationAsyncListener;
import com.ceos.cgv.domain.reservation.event.ReservationConfirmedEvent;
import com.ceos.cgv.support.LogEventCapture;
import org.junit.jupiter.api.Test;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.lang.reflect.Method;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.ceos.cgv.support.LogEventCapture.keyValue;
import static org.assertj.core.api.Assertions.assertThat;

class NotificationAsyncConfigTest {
    private final NotificationAsyncConfig config = new NotificationAsyncConfig();

    @Test
    void 풀이_가득_차면_호출_스레드에서_실행하지_않고_경고를_남긴_뒤_작업을_버린다() throws Exception {
        NotificationProperties properties = new NotificationProperties(
                Duration.ZERO, new NotificationProperties.Async(1, 1, 0, Duration.ofSeconds(1)), null);
        ThreadPoolTaskExecutor executor = config.notificationTaskExecutor(properties);
        executor.afterPropertiesSet();
        CountDownLatch running = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean droppedTaskRan = new AtomicBoolean();
        try (LogEventCapture logs = LogEventCapture.of(NotificationAsyncConfig.class)) {
            executor.execute(() -> {
                running.countDown();
                await(release);
            });
            assertThat(running.await(5, TimeUnit.SECONDS)).isTrue();

            // 코어 1개가 사용 중이고 대기열이 없으므로 두 번째 작업은 거절된다. 예외 없이 돌아와야 한다.
            executor.execute(() -> droppedTaskRan.set(true));

            List<ILoggingEvent> rejected = logs.eventsNamed("notification_rejected");
            assertThat(rejected).hasSize(1);
            assertThat(rejected.getFirst().getLevel()).isEqualTo(Level.WARN);
            assertThat(keyValue(rejected.getFirst(), "activeCount")).isEqualTo(1);
        } finally {
            release.countDown();
            executor.shutdown();
        }
        assertThat(droppedTaskRan).isFalse();
    }

    @Test
    void 알림_스레드_풀은_이름_접두사와_종료_대기_설정을_갖는다() {
        NotificationProperties properties = new NotificationProperties(
                Duration.ZERO, new NotificationProperties.Async(2, 4, 100, Duration.ofSeconds(10)), null);
        ThreadPoolTaskExecutor executor = config.notificationTaskExecutor(properties);

        assertThat(executor.getCorePoolSize()).isEqualTo(2);
        assertThat(executor.getMaxPoolSize()).isEqualTo(4);
        assertThat(executor.getQueueCapacity()).isEqualTo(100);
        assertThat(executor.getThreadNamePrefix()).isEqualTo("notification-");
    }

    @Test
    void 처리되지_않은_발송_예외는_예매_번호와_예외_종류만_오류_로그로_남긴다() throws Exception {
        AsyncUncaughtExceptionHandler handler = config.notificationAsyncConfigurer().getAsyncUncaughtExceptionHandler();
        Method listener = ReservationNotificationAsyncListener.class
                .getMethod("onReservationConfirmed", ReservationConfirmedEvent.class);
        try (LogEventCapture logs = LogEventCapture.of(NotificationAsyncConfig.class)) {
            handler.handleUncaughtException(new IllegalStateException("provider down"), listener,
                    new ReservationConfirmedEvent(77L, 5L, Instant.parse("2030-01-01T01:00:00Z")));
            handler.handleUncaughtException(new IllegalArgumentException("no event argument"), listener);

            List<ILoggingEvent> failed = logs.eventsNamed("notification_failed");
            assertThat(failed).hasSize(2);
            ILoggingEvent withEvent = failed.getFirst();
            assertThat(withEvent.getLevel()).isEqualTo(Level.ERROR);
            assertThat(keyValue(withEvent, "method")).isEqualTo("onReservationConfirmed");
            assertThat(keyValue(withEvent, "exception")).isEqualTo(IllegalStateException.class.getName());
            assertThat(keyValue(withEvent, "reservationId")).isEqualTo(77L);
            assertThat(withEvent.getFormattedMessage()).doesNotContain("provider down");
            assertThat(keyValue(failed.get(1), "reservationId")).isNull();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
