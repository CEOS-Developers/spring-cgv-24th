package com.ceos.cgv.domain.notification.listener;

import com.ceos.cgv.domain.notification.messaging.ReservationNotificationConsumer;
import com.ceos.cgv.domain.notification.outbox.relay.NotificationOutboxRelayScheduler;
import com.ceos.cgv.domain.notification.support.RabbitmqIntegrationTest;
import com.ceos.cgv.domain.notification.support.RabbitmqNotificationFixture;
import com.ceos.cgv.domain.payment.dto.response.PaymentOrderResponse;
import com.ceos.cgv.domain.payment.enums.PaymentOperationStatus;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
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

    @Test
    void 결제_응답은_outbox_저장까지만_기다리고_알림은_릴레이와_브로커를_거쳐_컨슈머_스레드에서_끝난다() throws Exception {
        PaymentOrderResponse order = order(1, 2);

        NotificationTiming timing = approveAndMeasure(order);
        printTiming("rabbitmq", timing);

        assertThat(timing.response().status()).isEqualTo(PaymentOperationStatus.SUCCEEDED);
        assertThat(reservationStatus(order)).isEqualTo("RESERVED");
        assertThat(timing.sentBeforeReturn()).as("응답이 돌아온 시점에 알림은 아직 끝나지 않았다").isFalse();
        assertThat(timing.responseMs()).isLessThan(SIMULATED_DELAY.toMillis());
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
    }
}
