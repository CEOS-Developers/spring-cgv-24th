package com.ceos.cgv.domain.notification.messaging;

import com.ceos.cgv.domain.notification.support.RabbitmqBrokerFixture;
import com.ceos.cgv.domain.notification.support.RabbitmqIntegrationTest;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** auto-startup=false 로 컨슈머 없이 기동한 앱이 발행한 메시지가 큐에 남았다가, 컨슈머를 시작하면 처리되는지 확인한다. */
@RabbitmqIntegrationTest
@TestPropertySource(properties = {
        "cgv.notification.simulated-delay=0ms",
        "cgv.notification.consumer.auto-startup=false",
        "cgv.notification.outbox.relay-enabled=false"
})
class ReservationNotificationConsumerAutoStartupIntegrationTest extends RabbitmqBrokerFixture {
    @Autowired RabbitListenerEndpointRegistry registry;
    @Autowired ReservationNotificationPublisher publisher;

    @Test
    void 컨슈머를_시작하지_않고_기동하면_메시지가_큐에_쌓이고_나중에_시작하면_처리한다() {
        MessageListenerContainer container = registry.getListenerContainer(ReservationNotificationConsumer.LISTENER_ID);
        assertThat(container.isRunning()).isFalse();

        publisher.publish(message(1));
        publisher.publish(message(2));

        Awaitility.await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(readyMessages(NotificationTopology.RESERVATION_CONFIRMED_QUEUE)).isEqualTo(2));
        assertThat(sendAttempts()).isZero();

        container.start();

        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(sendAttempts()).isEqualTo(2));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_delivery", Integer.class)).isEqualTo(2);
    }

    private static ReservationNotificationMessage message(long reservationId) {
        return ReservationNotificationMessage.builder().eventId(UUID.randomUUID().toString())
                .reservationId(reservationId).userId(8911L).confirmedAt(Instant.now()).build();
    }
}
