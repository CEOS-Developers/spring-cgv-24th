package com.ceos.cgv.domain.notification.messaging;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import com.ceos.cgv.domain.notification.config.NotificationRabbitProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 예매 확정 알림 메시지를 exchange 로 보내고 브로커의 확인까지 기다린다.
 * 성공은 "confirm 이 ack 이고 라우팅 실패로 돌아온 메시지도 없다"일 때만이다.
 * convertAndSend 만 호출하면 브로커가 받았는지 알 수 없고, confirm 만 보면 큐가 없어 버려진 메시지도 성공으로 보인다.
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
                throw new NotificationPublishException(
                        "Broker rejected notification message: eventId=%s reason=%s".formatted(message.eventId(), confirm.reason()));
            }
            if (correlation.getReturned() != null) {
                throw new NotificationPublishException(
                        "Notification message was not routed to any queue: eventId=%s reply=%s".formatted(
                                message.eventId(), correlation.getReturned().getReplyText()));
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new NotificationPublishException("Interrupted while waiting for broker confirm: eventId=" + message.eventId(), exception);
        } catch (TimeoutException exception) {
            throw new NotificationPublishException("Broker confirm timed out: eventId=" + message.eventId(), exception);
        } catch (ExecutionException | AmqpException exception) {
            throw new NotificationPublishException("Notification publish failed: eventId=" + message.eventId(), exception);
        }
    }
}
