package com.ceos.cgv.domain.notification.listener;

import com.ceos.cgv.domain.notification.messaging.ReservationNotificationConsumer;
import com.ceos.cgv.domain.notification.support.RabbitmqIntegrationTest;
import com.ceos.cgv.domain.notification.support.RabbitmqNotificationFixture;
import com.ceos.cgv.domain.payment.dto.response.PaymentOrderResponse;
import com.ceos.cgv.domain.payment.enums.PaymentOperationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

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
    void 결제_응답은_브로커_발행과_알림_발송을_기다리지_않고_알림은_컨슈머_스레드에서_끝난다() throws Exception {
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
    }

    @Test
    void rabbitmq_모드에서는_async_리스너_대신_컨슈머가_등록되고_프로필_설정이_적용된다() {
        assertThat(context.getBeanNamesForType(ReservationNotificationAsyncListener.class)).isEmpty();
        assertThat(context.getBeanNamesForType(ReservationNotificationConsumer.class)).hasSize(1);
        assertThat(connectionFactory.getCacheProperties().get("localPort")).isNotEqualTo("0");
        assertThat(environment.getProperty("management.health.rabbit.enabled")).isEqualTo("true");
        assertThat(environment.getProperty("spring.rabbitmq.listener.simple.retry.max-retries")).isEqualTo("2");
    }
}
