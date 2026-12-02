package com.ceos.cgv.domain.notification.messaging;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import com.ceos.cgv.domain.notification.config.NotificationRabbitProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConversionException;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 예매 확정 알림 메시지를 exchange 로 보내고 브로커의 확인까지 기다린다.
 * 성공은 "confirm 이 ack 이고 라우팅 실패로 돌아온 메시지도 없다"일 때만이다.
 * convertAndSend 만 호출하면 브로커가 받았는지 알 수 없고, confirm 만 보면 큐가 없어 버려진 메시지도 성공으로 보인다.
 *
 * 실패는 성격을 붙여 던진다(NotificationPublishFailure). 릴레이가 브로커 불가는 계속 다시 시도하고 영구 실패만 포기하기 위해서다.
 * - 브로커 불가: 연결 실패(AmqpException), confirm 타임아웃, 인터럽트, confirm 전에 채널이 닫힌 nack.
 * - 영구: reason 이 없는 nack(브로커가 거절), 라우팅 실패로 돌아온 메시지, 메시지 변환 실패.
 *
 * nack 의 두 종류는 reason 으로 가른다. Spring AMQP 는 채널이 confirm 을 기다리는 중에 닫힐 때만 대기 중인 confirm 을
 * 사유 문자열이 있는 nack 으로 만들고(PublisherCallbackChannelImpl), 브로커가 보낸 basic.nack 에는 사유가 없다.
 * 연결이 끊긴 순간의 발행을 영구 실패로 세지 않기 위해서다.
 *
 * 연결 시간은 spring.rabbitmq.connection-timeout 이 정하며 confirmTimeout 의 대기 시간과 별개다.
 */
@Component
@ConditionalOnRabbitmqDelivery
@RequiredArgsConstructor
public class ReservationNotificationPublisher {
    private final RabbitTemplate rabbitTemplate;
    private final NotificationRabbitProperties properties;

    public void publish(ReservationNotificationMessage message) {
        CorrelationData correlation = new CorrelationData(message.eventId());
        try {
            rabbitTemplate.convertAndSend(NotificationTopology.EXCHANGE,
                    NotificationTopology.RESERVATION_CONFIRMED_ROUTING_KEY, message, amqp -> {
                        // messageId 는 소비자 쪽 중복 판정과 로그 추적에 쓰는 eventId 와 같다.
                        amqp.getMessageProperties().setMessageId(message.eventId());
                        amqp.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                        return amqp;
                    }, correlation);
            CorrelationData.Confirm confirm = correlation.getFuture()
                    .get(properties.confirmTimeout().toMillis(), TimeUnit.MILLISECONDS);
            if (!confirm.ack()) {
                throw nack(message, confirm);
            }
            if (correlation.getReturned() != null) {
                throw new NotificationPublishException(
                        "Notification message was not routed to any queue: eventId=%s reply=%s".formatted(
                                message.eventId(), correlation.getReturned().getReplyText()),
                        NotificationPublishFailure.PERMANENT);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new NotificationPublishException("Interrupted while waiting for broker confirm: eventId=" + message.eventId(),
                    exception, NotificationPublishFailure.BROKER_UNAVAILABLE);
        } catch (TimeoutException exception) {
            throw new NotificationPublishException("Broker confirm timed out: eventId=" + message.eventId(),
                    exception, NotificationPublishFailure.BROKER_UNAVAILABLE);
        } catch (MessageConversionException exception) {
            // 같은 메시지는 몇 번을 보내도 변환되지 않는다.
            throw new NotificationPublishException("Notification message could not be converted: eventId=" + message.eventId(),
                    exception, NotificationPublishFailure.PERMANENT);
        } catch (ExecutionException | AmqpException exception) {
            throw new NotificationPublishException("Notification publish failed: eventId=" + message.eventId(),
                    exception, NotificationPublishFailure.BROKER_UNAVAILABLE);
        }
    }

    private static NotificationPublishException nack(ReservationNotificationMessage message, CorrelationData.Confirm confirm) {
        boolean channelClosed = confirm.reason() != null && !confirm.reason().isBlank();
        return new NotificationPublishException(
                "%s: eventId=%s reason=%s".formatted(channelClosed
                                ? "Channel closed before the broker confirmed the notification message"
                                : "Broker rejected notification message",
                        message.eventId(), confirm.reason()),
                channelClosed ? NotificationPublishFailure.BROKER_UNAVAILABLE : NotificationPublishFailure.PERMANENT);
    }
}
