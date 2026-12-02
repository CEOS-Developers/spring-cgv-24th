package com.ceos.cgv.domain.notification.listener;

import ch.qos.logback.classic.spi.ILoggingEvent;
import com.ceos.cgv.domain.notification.config.NotificationAsyncConfig;
import com.ceos.cgv.domain.notification.support.NotificationTimingFixture;
import com.ceos.cgv.domain.payment.dto.response.PaymentOperationResponse;
import com.ceos.cgv.domain.payment.dto.response.PaymentOrderResponse;
import com.ceos.cgv.domain.payment.enums.PaymentOperationStatus;
import com.ceos.cgv.support.LogEventCapture;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.annotation.DirtiesContext;

import java.time.Duration;
import java.util.List;

import static com.ceos.cgv.support.LogEventCapture.keyValue;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

/** 결제 승인 응답과 알림 발송이 서로 다른 스레드에서 끝나는지 실제 승인 흐름으로 확인한다. */
@SpringBootTest(properties = "cgv.notification.simulated-delay=1500ms")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ReservationNotificationAsyncListenerIntegrationTest extends NotificationTimingFixture {
    @Autowired ApplicationContext context;
    @Autowired ThreadPoolTaskExecutor notificationTaskExecutor;

    @Test
    void 결제_응답은_알림_발송을_기다리지_않고_알림은_전용_스레드에서_이어서_끝난다() throws Exception {
        PaymentOrderResponse order = order(1, 2);

        NotificationTiming timing = approveAndMeasure(order);
        printTiming("async", timing);

        assertThat(timing.response().status()).isEqualTo(PaymentOperationStatus.SUCCEEDED);
        assertThat(reservationStatus(order)).isEqualTo("RESERVED");
        assertThat(timing.sentBeforeReturn()).as("응답이 돌아온 시점에 알림은 아직 끝나지 않았다").isFalse();
        assertThat(timing.responseMs()).isLessThan(SIMULATED_DELAY.toMillis());
        assertThat(timing.notificationCompletedMs()).isGreaterThanOrEqualTo(SIMULATED_DELAY.toMillis());
        assertThat(timing.sendThread()).startsWith("notification-");
        verify(sender).send(any());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_outbox", Integer.class))
                .as("async 모드는 outbox 를 쓰지 않는다").isZero();
    }

    @Test
    void 알림_풀은_설정값을_따르고_Spring_Boot_기본_작업_실행기도_유지된다() {
        assertThat(notificationTaskExecutor.getCorePoolSize()).isEqualTo(2);
        assertThat(notificationTaskExecutor.getMaxPoolSize()).isEqualTo(4);
        assertThat(notificationTaskExecutor.getQueueCapacity()).isEqualTo(100);
        assertThat(notificationTaskExecutor.getThreadNamePrefix()).isEqualTo("notification-");
        assertThat(context.containsBean("applicationTaskExecutor")).isTrue();
    }

    @Test
    void 알림_발송이_실패해도_결제_승인은_성공하고_실패는_오류_로그로만_남는다() {
        PaymentOrderResponse order = order(1, 2);
        doThrow(new IllegalStateException("provider down")).when(sender).send(any());

        try (LogEventCapture logs = LogEventCapture.of(NotificationAsyncConfig.class)) {
            PaymentOperationResponse response = approve(order);

            assertThat(response.status()).isEqualTo(PaymentOperationStatus.SUCCEEDED);
            assertThat(reservationStatus(order)).isEqualTo("RESERVED");
            Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(
                    () -> assertThat(logs.eventsNamed("notification_failed")).hasSize(1));
            ILoggingEvent failed = logs.eventsNamed("notification_failed").getFirst();
            assertThat(keyValue(failed, "reservationId")).isEqualTo(order.reservationId());
            assertThat(keyValue(failed, "exception")).isEqualTo(IllegalStateException.class.getName());
            assertThat(keyValue(failed, "method")).isEqualTo("onReservationConfirmed");
        }
        assertThat(reservationStatus(order)).isEqualTo("RESERVED");
    }
}
