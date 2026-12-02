package com.ceos.cgv.domain.notification.delivery;

import com.ceos.cgv.domain.notification.messaging.NotificationDeadLetterConfig;
import com.ceos.cgv.domain.notification.messaging.NotificationTopology;
import com.ceos.cgv.domain.notification.messaging.ReservationNotificationMessage;
import com.ceos.cgv.domain.notification.messaging.ReservationNotificationPublisher;
import com.ceos.cgv.domain.notification.support.RabbitmqBrokerFixture;
import com.ceos.cgv.domain.notification.support.RabbitmqIntegrationTest;
import com.ceos.cgv.support.LogEventCapture;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecoverer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static com.ceos.cgv.support.LogEventCapture.keyValue;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

/**
 * 실제 RabbitMQ 로 중복 전달, 재시도, dead letter 를 확인한다.
 * 릴레이를 꺼서 outbox 를 거치지 않고 발행자로 큐에 직접 넣는다. 컨슈머 쪽 신뢰성만 따로 본다.
 */
@RabbitmqIntegrationTest
@TestPropertySource(properties = {
        "cgv.notification.simulated-delay=0ms",
        "cgv.notification.outbox.relay-enabled=false"
})
class NotificationReliabilityRabbitIntegrationTest extends RabbitmqBrokerFixture {
    @Autowired ReservationNotificationPublisher publisher;

    @Test
    void 같은_이벤트가_세_번_전달돼도_발송은_한_번이고_처리_이력은_한_행이다() {
        ReservationNotificationMessage message = message();

        try (LogEventCapture logs = LogEventCapture.of(NotificationDeliveryService.class)) {
            for (int i = 0; i < 3; i++) {
                publisher.publish(message);
            }
            Awaitility.await().atMost(Duration.ofSeconds(15)).untilAsserted(
                    () -> assertThat(logs.eventsNamed("notification_duplicate_skipped")).hasSize(2));
            assertThat(keyValue(logs.eventsNamed("notification_duplicate_skipped").getFirst(), "eventId"))
                    .isEqualTo(message.eventId());
        }

        long sent = sendAttempts();
        int deliveryRows = deliveryRows(message);
        System.out.printf("[duplicate] published=3 sent=%d deliveryRows=%d%n", sent, deliveryRows);
        assertThat(sent).isEqualTo(1);
        assertThat(deliveryRows).isEqualTo(1);
        assertThat(readyMessages(NotificationTopology.DEAD_LETTER_QUEUE)).isZero();
    }

    @Test
    void 앞의_두_번이_실패해도_재시도로_세_번째에_성공하면_이력이_한_행이고_dead_letter는_없다() {
        ReservationNotificationMessage message = message();
        doThrow(new IllegalStateException("provider down"))
                .doThrow(new IllegalStateException("provider down"))
                .doCallRealMethod().when(sender).send(any());

        long startedNanos = System.nanoTime();
        publisher.publish(message);
        Awaitility.await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(deliveryRows(message)).isEqualTo(1));
        long elapsedMs = Duration.ofNanos(System.nanoTime() - startedNanos).toMillis();

        System.out.printf("[retry-success] attempts=%d deliveryRows=%d dlqMessages=%d elapsedMs=%d%n",
                sendAttempts(), deliveryRows(message), readyMessages(NotificationTopology.DEAD_LETTER_QUEUE), elapsedMs);
        assertThat(sendAttempts()).isEqualTo(3);
        assertThat(readyMessages(NotificationTopology.DEAD_LETTER_QUEUE)).isZero();
        assertThat(readyMessages(NotificationTopology.RESERVATION_CONFIRMED_QUEUE)).isZero();
        // 재시도 사이에는 1초, 2초를 기다린다.
        assertThat(elapsedMs).isGreaterThanOrEqualTo(3_000);
    }

    @Test
    void 재시도를_모두_쓰면_예외_헤더와_함께_dead_letter_큐로_가고_처리_이력은_남지_않는다() {
        ReservationNotificationMessage message = message();
        doThrow(new IllegalStateException("provider down")).when(sender).send(any());

        long startedNanos = System.nanoTime();
        try (LogEventCapture deadLetters = LogEventCapture.of(NotificationDeadLetterConfig.class);
             LogEventCapture attempts = LogEventCapture.of(NotificationDeliveryService.class)) {
            publisher.publish(message);
            Awaitility.await().atMost(Duration.ofSeconds(20)).untilAsserted(
                    () -> assertThat(readyMessages(NotificationTopology.DEAD_LETTER_QUEUE)).isEqualTo(1));
            long elapsedMs = Duration.ofNanos(System.nanoTime() - startedNanos).toMillis();

            long dlqMessages = readyMessages(NotificationTopology.DEAD_LETTER_QUEUE);
            Message dead = rabbitTemplate.receive(NotificationTopology.DEAD_LETTER_QUEUE, 5_000);
            assertThat(dead).isNotNull();
            assertThat(dead.getMessageProperties().getMessageId()).isEqualTo(message.eventId());
            assertThat(dead.getMessageProperties().getHeaders())
                    .containsKeys(RepublishMessageRecoverer.X_EXCEPTION_MESSAGE,
                            RepublishMessageRecoverer.X_EXCEPTION_STACKTRACE,
                            RepublishMessageRecoverer.X_ORIGINAL_EXCHANGE,
                            RepublishMessageRecoverer.X_ORIGINAL_ROUTING_KEY)
                    .containsEntry(RepublishMessageRecoverer.X_ORIGINAL_EXCHANGE, NotificationTopology.EXCHANGE)
                    .containsEntry(RepublishMessageRecoverer.X_ORIGINAL_ROUTING_KEY,
                            NotificationTopology.RESERVATION_CONFIRMED_ROUTING_KEY);
            assertThat(String.valueOf(dead.getMessageProperties().getHeaders().get(RepublishMessageRecoverer.X_EXCEPTION_MESSAGE)))
                    .contains("provider down");

            assertThat(sendAttempts()).isEqualTo(3);
            assertThat(attempts.eventsNamed("notification_delivery_failed")).hasSize(3);
            // 복구기는 confirm 을 받은 뒤에 로그를 남기므로 DLQ 에 메시지가 보이는 시점에 로그가 아직 없을 수 있다.
            Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
                assertThat(deadLetters.eventsNamed("notification_dead_lettered")).hasSize(1);
                assertThat(keyValue(deadLetters.eventsNamed("notification_dead_lettered").getFirst(), "eventId"))
                        .isEqualTo(message.eventId());
            });
            assertThat(deliveryRows(message)).isZero();
            assertThat(readyMessages(NotificationTopology.RESERVATION_CONFIRMED_QUEUE)).isZero();

            System.out.printf("[dlq] attempts=%d dlqMessages=%d deliveryRows=%d exceptionHeader=\"%s\" elapsedMs=%d%n",
                    sendAttempts(), dlqMessages, deliveryRows(message),
                    dead.getMessageProperties().getHeaders().get(RepublishMessageRecoverer.X_EXCEPTION_MESSAGE),
                    elapsedMs);
        }
    }

    @Test
    void 발송_뒤_이력_저장이_실패해도_재발송이나_dead_letter_없이_한_번만_발송하고_ack_한다() {
        // 이 예매 번호의 이력 INSERT 만 DB 가 거절하게 한다. 이력 확인 질의와 발송은 정상이라 "발송했지만 기록하지 못함"이 된다.
        jdbc.execute("ALTER TABLE notification_delivery ADD CONSTRAINT ck_test_reject_reservation CHECK (reservation_id <> 41)");
        ReservationNotificationMessage message = message();
        try (LogEventCapture logs = LogEventCapture.of(NotificationDeliveryService.class)) {
            publisher.publish(message);

            Awaitility.await().atMost(Duration.ofSeconds(15)).untilAsserted(
                    () -> assertThat(logs.eventsNamed("notification_sent_unrecorded")).hasSize(1));
            // 재전달이나 재시도가 있다면 이 시간 안에 발송이 더 일어난다.
            Awaitility.await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(8))
                    .untilAsserted(() -> assertThat(sendAttempts()).isEqualTo(1));
            Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(
                    () -> assertThat(readyMessages(NotificationTopology.RESERVATION_CONFIRMED_QUEUE)).isZero());
            assertThat(readyMessages(NotificationTopology.DEAD_LETTER_QUEUE)).isZero();
            assertThat(deliveryRows(message)).isZero();
            assertThat(logs.eventsNamed("notification_delivery_failed")).isEmpty();
            System.out.printf("[sent-unrecorded] sendAttempts=%d deliveryRows=%d dlqMessages=%d queuedMessages=%d%n",
                    sendAttempts(), deliveryRows(message), readyMessages(NotificationTopology.DEAD_LETTER_QUEUE),
                    readyMessages(NotificationTopology.RESERVATION_CONFIRMED_QUEUE));
        } finally {
            jdbc.execute("ALTER TABLE notification_delivery DROP CONSTRAINT ck_test_reject_reservation");
        }
    }

    private int deliveryRows(ReservationNotificationMessage message) {
        return jdbc.queryForObject("SELECT count(*) FROM notification_delivery WHERE event_id=?",
                Integer.class, message.eventId());
    }

    private static ReservationNotificationMessage message() {
        return ReservationNotificationMessage.builder().eventId(UUID.randomUUID().toString())
                .reservationId(41L).userId(8911L).confirmedAt(Instant.parse("2026-12-02T01:02:03Z")).build();
    }
}
