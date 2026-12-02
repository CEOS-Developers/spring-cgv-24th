package com.ceos.cgv.domain.notification.messaging;

import com.ceos.cgv.domain.notification.support.RabbitmqBrokerFixture;
import com.ceos.cgv.domain.notification.support.RabbitmqIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 발행자가 브로커의 확인을 받은 경우에만 성공하고, 큐가 없어 버려진 메시지는 실패로 다루는지 확인한다. */
@RabbitmqIntegrationTest
@TestPropertySource(properties = "cgv.notification.simulated-delay=0ms")
class ReservationNotificationPublisherIntegrationTest extends RabbitmqBrokerFixture {
    @Autowired ReservationNotificationPublisher publisher;
    @Autowired RabbitListenerEndpointRegistry registry;
    @Autowired Binding reservationConfirmedBinding;

    @BeforeEach
    void stopConsumer() {
        // 메시지를 소비하지 않게 멈춰 두고 큐에 실제로 무엇이 들어갔는지 직접 꺼내 본다.
        registry.getListenerContainer(ReservationNotificationConsumer.LISTENER_ID).stop();
    }

    @Test
    void 발행한_메시지는_eventId를_messageId로_갖는_영속_JSON_메시지로_큐에_들어간다() {
        ReservationNotificationMessage message = message();

        publisher.publish(message);

        Message received = rabbitTemplate.receive(NotificationTopology.RESERVATION_CONFIRMED_QUEUE, 5_000);
        assertThat(received).isNotNull();
        assertThat(received.getMessageProperties().getMessageId()).isEqualTo(message.eventId());
        assertThat(received.getMessageProperties().getReceivedDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
        assertThat(received.getMessageProperties().getContentType()).isEqualTo("application/json");
        assertThat(new String(received.getBody(), StandardCharsets.UTF_8))
                .contains("\"eventId\":\"" + message.eventId() + "\"")
                .contains("\"reservationId\":" + message.reservationId());
        // 리스너 어댑터가 하듯 메서드 파라미터 타입을 알려 주면 JSON 이 같은 record 로 돌아온다.
        received.getMessageProperties().setInferredArgumentType(ReservationNotificationMessage.class);
        Object converted = rabbitTemplate.getMessageConverter().fromMessage(received);
        assertThat(converted).isEqualTo(message);
    }

    @Test
    void 맞는_큐가_없어_라우팅에_실패하면_confirm이_ack여도_발행은_실패로_다룬다() {
        amqpAdmin.removeBinding(reservationConfirmedBinding);
        try {
            ReservationNotificationMessage message = message();

            assertThatThrownBy(() -> publisher.publish(message))
                    .isInstanceOfSatisfying(NotificationPublishException.class, exception ->
                            assertThat(exception.getFailure()).isEqualTo(NotificationPublishFailure.PERMANENT))
                    .hasMessageContaining("not routed")
                    .hasMessageContaining(message.eventId());
            assertThat(readyMessages(NotificationTopology.RESERVATION_CONFIRMED_QUEUE)).isZero();
        } finally {
            amqpAdmin.declareBinding(reservationConfirmedBinding);
        }
    }

    private static ReservationNotificationMessage message() {
        return ReservationNotificationMessage.builder().eventId(UUID.randomUUID().toString())
                .reservationId(41L).userId(8911L).confirmedAt(Instant.parse("2026-12-02T01:02:03Z")).build();
    }
}
