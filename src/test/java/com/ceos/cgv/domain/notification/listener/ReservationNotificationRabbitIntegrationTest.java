package com.ceos.cgv.domain.notification.listener;

import com.ceos.cgv.domain.notification.messaging.ReservationNotificationConsumer;
import com.ceos.cgv.domain.notification.outbox.relay.NotificationOutboxRelayScheduler;
import com.ceos.cgv.domain.notification.support.RabbitmqIntegrationTest;
import com.ceos.cgv.domain.notification.support.RabbitmqNotificationFixture;
import com.ceos.cgv.domain.payment.dto.response.PaymentOperationResponse;
import com.ceos.cgv.domain.payment.dto.response.PaymentOrderResponse;
import com.ceos.cgv.domain.payment.enums.PaymentOperationStatus;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

/** 실제 결제 승인 흐름에서 응답이 먼저 돌아가고, 알림은 브로커를 거쳐 컨슈머 스레드에서 끝나는지 확인한다. */
@RabbitmqIntegrationTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@TestPropertySource(properties = "cgv.notification.simulated-delay=1500ms")
class ReservationNotificationRabbitIntegrationTest extends RabbitmqNotificationFixture {
    @Autowired ApplicationContext context;
    @Autowired Environment environment;
    @Autowired CachingConnectionFactory connectionFactory;
    @Autowired ThreadPoolTaskScheduler taskScheduler;

    @Test
    void 알림_발송이_끝나지_않아도_결제_응답은_먼저_돌아오고_발송은_컨슈머_스레드에서_막힌다() throws Exception {
        PaymentOrderResponse order = order(1, 2);
        BlockedSend blocked = blockSender();
        try {
            PaymentOperationResponse response = approve(order);

            // 발송은 래치에 막혀 있어 테스트가 풀어 주기 전에는 끝날 수 없다. 응답이 발송을 기다렸다면 대기 시간이 끝나서야 돌아왔을 것이다.
            assertThat(blocked.wasReleasedByTimeout()).as("응답이 막힌 발송을 기다렸다").isFalse();
            assertThat(blocked.isFinished()).isFalse();
            assertThat(response.status()).isEqualTo(PaymentOperationStatus.SUCCEEDED);
            assertThat(reservationStatus(order)).isEqualTo("RESERVED");
            // outbox 행은 승인과 함께 커밋되어 있다. 알림은 그 뒤 릴레이와 브로커를 거쳐 컨슈머 스레드에서 시작해 막힌다.
            assertThat(blocked.awaitEntered(Duration.ofSeconds(15))).as("릴레이와 브로커를 거친 발송이 시작되어 막혀 있다").isTrue();
            assertThat(blocked.isFinished()).isFalse();
        } finally {
            blocked.release();
        }
        assertThat(blocked.awaitFinished(Duration.ofSeconds(5))).isTrue();
        // 막혔던 발송이 끝나면 승인 한 번이 outbox 발행 완료 표시와 처리 이력 한 행으로 끝난다.
        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(jdbc.queryForList(
                    "SELECT status FROM notification_outbox WHERE reservation_id=?", String.class, order.reservationId()))
                    .containsExactly("PUBLISHED");
            assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_delivery WHERE reservation_id=?",
                    Integer.class, order.reservationId())).isEqualTo(1);
        });
    }

    /** 응답 시간과 알림 완료 시간을 재서 출력한다. 시간의 상한은 단언하지 않는다. 응답이 먼저 돌아오는지는 위 테스트가 래치로 확인한다. */
    @Test
    void 알림은_릴레이와_브로커를_거쳐_컨슈머_스레드에서_발송_지연만큼_걸려_끝나고_시간을_출력한다() throws Exception {
        PaymentOrderResponse order = order(1, 2);

        NotificationTiming timing = approveAndMeasure(order);
        printTiming("rabbitmq", timing);

        assertThat(timing.response().status()).isEqualTo(PaymentOperationStatus.SUCCEEDED);
        assertThat(reservationStatus(order)).isEqualTo("RESERVED");
        assertThat(timing.notificationCompletedMs()).isGreaterThanOrEqualTo(SIMULATED_DELAY.toMillis());
        assertThat(timing.sendThread()).startsWith(ReservationNotificationConsumer.LISTENER_ID);
        verify(sender).send(any());

        // 승인 한 번이 outbox 한 행, 발행 완료 표시, 처리 이력 한 행으로 끝난다.
        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            assertThat(jdbc.queryForList(
                    "SELECT status FROM notification_outbox WHERE reservation_id=?", String.class, order.reservationId()))
                    .containsExactly("PUBLISHED");
            assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_delivery WHERE reservation_id=?",
                    Integer.class, order.reservationId())).isEqualTo(1);
        });
    }

    @Test
    void rabbitmq_모드에서는_async_리스너_대신_컨슈머가_등록되고_프로필_설정이_적용된다() {
        assertThat(context.getBeanNamesForType(ReservationNotificationAsyncListener.class)).isEmpty();
        assertThat(context.getBeanNamesForType(ReservationNotificationConsumer.class)).hasSize(1);
        assertThat(context.getBeanNamesForType(NotificationOutboxRelayScheduler.class)).as("릴레이 스케줄러 기본값은 켬").hasSize(1);
        assertThat(connectionFactory.getCacheProperties().get("localPort")).isNotEqualTo("0");
        assertThat(environment.getProperty("management.health.rabbit.enabled")).isEqualTo("true");
        assertThat(environment.getProperty("spring.rabbitmq.listener.simple.retry.max-retries")).isEqualTo("2");
        // 브로커가 응답하지 않아도 연결 생성이 3초 안에 끝나고, 릴레이가 붙잡혀도 다른 스케줄 작업이 돌 스레드가 하나 더 있다.
        assertThat(connectionFactory.getRabbitConnectionFactory().getConnectionTimeout()).isEqualTo(3_000);
        assertThat(taskScheduler.getScheduledThreadPoolExecutor().getCorePoolSize()).isEqualTo(2);
    }
}
