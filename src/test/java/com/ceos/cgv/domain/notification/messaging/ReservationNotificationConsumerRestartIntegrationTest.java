package com.ceos.cgv.domain.notification.messaging;

import com.ceos.cgv.domain.notification.support.RabbitmqIntegrationTest;
import com.ceos.cgv.domain.notification.support.RabbitmqBrokerFixture;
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

/** 컨슈머를 멈춘 동안 발행한 메시지가 큐에 남았다가 컨슈머가 다시 시작하면 처리되는지 확인한다. */
@RabbitmqIntegrationTest
@TestPropertySource(properties = "cgv.notification.simulated-delay=0ms")
class ReservationNotificationConsumerRestartIntegrationTest extends RabbitmqBrokerFixture {
    @Autowired RabbitListenerEndpointRegistry registry;
    @Autowired ReservationNotificationPublisher publisher;

    @Test
    void 컨슈머를_멈춘_동안_발행한_메시지는_큐에_쌓였다가_다시_시작하면_모두_처리된다() {
        MessageListenerContainer container = registry.getListenerContainer(ReservationNotificationConsumer.LISTENER_ID);
        container.stop();
        assertThat(container.isRunning()).isFalse();

        for (long reservationId = 1; reservationId <= 3; reservationId++) {
            publisher.publish(message(reservationId));
        }

        Awaitility.await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(readyMessages(NotificationTopology.RESERVATION_CONFIRMED_QUEUE)).isEqualTo(3));
        long queuedWhileStopped = readyMessages(NotificationTopology.RESERVATION_CONFIRMED_QUEUE);
        assertThat(sendAttempts()).as("멈춰 있는 동안에는 아무것도 발송되지 않는다").isZero();

        long restartedNanos = System.nanoTime();
        container.start();
        Awaitility.await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> assertThat(sendAttempts()).isEqualTo(3));
        long restartToCompletedMs = Duration.ofNanos(System.nanoTime() - restartedNanos).toMillis();
        Awaitility.await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(readyMessages(NotificationTopology.RESERVATION_CONFIRMED_QUEUE)).isZero());

        System.out.printf("[consumer-restart] queuedWhileStopped=%d processedAfterRestart=%d restartToCompletedMs=%d%n",
                queuedWhileStopped, sendAttempts(), restartToCompletedMs);
        assertThat(queuedWhileStopped).isEqualTo(3);
    }

    private static ReservationNotificationMessage message(long reservationId) {
        return ReservationNotificationMessage.builder().eventId(UUID.randomUUID().toString())
                .reservationId(reservationId).userId(8911L).confirmedAt(Instant.now()).build();
    }
}
