package com.ceos.cgv.domain.notification.messaging;

import com.ceos.cgv.domain.notification.config.NotificationRabbitProperties;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory.ConfirmType;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConversionException;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

/**
 * 발행 실패를 브로커 불가와 영구 실패로 나누는지 확인한다. Docker 가 필요 없다.
 * 브로커의 응답은 RabbitTemplate 목이 confirm future 를 채우는 것으로 흉내 내고, 연결 실패만 실제 클라이언트로 확인한다.
 */
class ReservationNotificationPublisherTest {
    private final RabbitTemplate template = mock(RabbitTemplate.class);
    private final ReservationNotificationPublisher publisher = new ReservationNotificationPublisher(
            template, new NotificationRabbitProperties(Duration.ofMillis(100)));

    @Test
    void confirm_이_ack_이고_돌아온_메시지가_없으면_성공한다() {
        broker(correlation -> correlation.getFuture().complete(new CorrelationData.Confirm(true, null)));

        assertThatCode(() -> publisher.publish(message())).doesNotThrowAnyException();
    }

    @Test
    void 브로커가_보낸_사유_없는_nack_도_나중에_다시_보낼_수_있는_브로커_불가다() {
        // basic.nack 은 큐 프로세스 내부 오류나 reject-publish 로 큐가 가득 찼을 때 온다.
        broker(correlation -> correlation.getFuture().complete(new CorrelationData.Confirm(false, null)));

        assertFailure(NotificationPublishFailure.BROKER_UNAVAILABLE, "Broker rejected");
    }

    @Test
    void confirm_을_받기_전에_채널이_닫혀_사유와_함께_온_nack_는_브로커_불가다() {
        // Spring AMQP 는 채널이 닫힐 때 대기 중인 confirm 을 사유가 있는 nack 으로 만든다.
        broker(correlation -> correlation.getFuture()
                .complete(new CorrelationData.Confirm(false, "Channel closed by application")));

        assertFailure(NotificationPublishFailure.BROKER_UNAVAILABLE, "Channel closed");
    }

    @Test
    void ack_여도_라우팅_실패로_돌아온_메시지가_있으면_영구_실패다() {
        broker(correlation -> {
            correlation.setReturned(new ReturnedMessage(new Message(new byte[0], new MessageProperties()),
                    312, "NO_ROUTE", "cgv.notification", "reservation.confirmed"));
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
        });

        assertFailure(NotificationPublishFailure.PERMANENT, "not routed");
    }

    @Test
    void confirm_이_제때_오지_않으면_브로커_불가다() {
        broker(correlation -> {
        });

        assertFailure(NotificationPublishFailure.BROKER_UNAVAILABLE, "timed out");
    }

    @Test
    void 응답을_기다리다_인터럽트되면_브로커_불가이고_인터럽트_상태를_되돌린다() {
        broker(correlation -> {
        });
        Thread.currentThread().interrupt();
        try {
            assertFailure(NotificationPublishFailure.BROKER_UNAVAILABLE, "Interrupted");
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void 보내는_도중_AMQP_예외는_브로커_불가다() {
        doThrow(new AmqpConnectException(new IOException("refused"))).when(template)
                .convertAndSend(anyString(), anyString(), any(Object.class), any(MessagePostProcessor.class),
                        any(CorrelationData.class));

        assertFailure(NotificationPublishFailure.BROKER_UNAVAILABLE, "publish failed");
    }

    @Test
    void 메시지를_변환할_수_없으면_영구_실패다() {
        doThrow(new MessageConversionException("cannot convert")).when(template)
                .convertAndSend(anyString(), anyString(), any(Object.class), any(MessagePostProcessor.class),
                        any(CorrelationData.class));

        assertFailure(NotificationPublishFailure.PERMANENT, "could not be converted");
    }

    @Test
    void 실제_클라이언트로_닫힌_포트에_연결하면_AmqpConnectException_이고_브로커_불가다() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        CachingConnectionFactory connectionFactory = new CachingConnectionFactory("127.0.0.1", closedPort);
        connectionFactory.setPublisherConfirmType(ConfirmType.CORRELATED);
        connectionFactory.setPublisherReturns(true);
        connectionFactory.setConnectionTimeout(1_000);
        RabbitTemplate real = new RabbitTemplate(connectionFactory);
        real.setMandatory(true);
        real.setMessageConverter(new JacksonJsonMessageConverter());
        try {
            assertThatThrownBy(() -> new ReservationNotificationPublisher(real,
                    new NotificationRabbitProperties(Duration.ofSeconds(1))).publish(message()))
                    .isInstanceOfSatisfying(NotificationPublishException.class, exception -> {
                        assertThat(exception.getFailure()).isEqualTo(NotificationPublishFailure.BROKER_UNAVAILABLE);
                        assertThat(exception).hasCauseInstanceOf(AmqpConnectException.class);
                    });
        } finally {
            connectionFactory.destroy();
        }
    }

    @Test
    void 발행_예외가_아닌_실패는_영구로_분류한다() {
        assertThat(NotificationPublishFailure.classify(new IllegalStateException("unknown")))
                .isEqualTo(NotificationPublishFailure.PERMANENT);
        assertThat(NotificationPublishFailure.classify(
                new NotificationPublishException("down", NotificationPublishFailure.BROKER_UNAVAILABLE)))
                .isEqualTo(NotificationPublishFailure.BROKER_UNAVAILABLE);
    }

    private void broker(Consumer<CorrelationData> answer) {
        doAnswer(invocation -> {
            answer.accept(invocation.getArgument(4, CorrelationData.class));
            return null;
        }).when(template).convertAndSend(anyString(), anyString(), any(Object.class), any(MessagePostProcessor.class),
                any(CorrelationData.class));
    }

    private void assertFailure(NotificationPublishFailure expected, String messagePart) {
        assertThatThrownBy(() -> publisher.publish(message()))
                .isInstanceOfSatisfying(NotificationPublishException.class,
                        exception -> assertThat(exception.getFailure()).isEqualTo(expected))
                .hasMessageContaining(messagePart);
    }

    private static ReservationNotificationMessage message() {
        return ReservationNotificationMessage.builder().eventId(UUID.randomUUID().toString())
                .reservationId(41L).userId(8911L).confirmedAt(Instant.parse("2026-12-02T01:02:03Z")).build();
    }
}
