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
    void 알림_발송이_끝나지_않아도_결제_응답은_먼저_돌아온다() throws Exception {
        PaymentOrderResponse order = order(1, 2);
        BlockedSend blocked = blockSender();
        try {
            PaymentOperationResponse response = approve(order);

            // 발송은 래치에 막혀 있어 테스트가 풀어 주기 전에는 끝날 수 없다. 응답이 발송을 기다렸다면 대기 시간이 끝나서야 돌아왔을 것이다.
            assertThat(blocked.wasReleasedByTimeout()).as("응답이 막힌 발송을 기다렸다").isFalse();
            assertThat(blocked.isFinished()).isFalse();
            assertThat(response.status()).isEqualTo(PaymentOperationStatus.SUCCEEDED);
            assertThat(reservationStatus(order)).isEqualTo("RESERVED");
            assertThat(blocked.awaitEntered(Duration.ofSeconds(5))).as("발송은 전용 스레드에서 따로 시작되어 막혀 있다").isTrue();
            assertThat(blocked.isFinished()).isFalse();
        } finally {
            blocked.release();
        }
        assertThat(blocked.awaitFinished(Duration.ofSeconds(5))).isTrue();
    }

    /** 응답 시간과 알림 완료 시간을 재서 출력한다. 시간의 상한은 단언하지 않는다. 응답이 먼저 돌아오는지는 위 테스트가 래치로 확인한다. */
    @Test
    void 알림은_전용_스레드에서_발송_지연만큼_걸려_끝나고_응답_시간과_함께_출력한다() throws Exception {
        PaymentOrderResponse order = order(1, 2);

        NotificationTiming timing = approveAndMeasure(order);
        printTiming("async", timing);

        assertThat(timing.response().status()).isEqualTo(PaymentOperationStatus.SUCCEEDED);
        assertThat(reservationStatus(order)).isEqualTo("RESERVED");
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
