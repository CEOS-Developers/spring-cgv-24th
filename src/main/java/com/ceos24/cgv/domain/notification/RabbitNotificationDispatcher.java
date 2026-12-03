package com.ceos24.cgv.domain.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "notification", name = "transport", havingValue = "rabbit")
public class RabbitNotificationDispatcher implements NotificationDispatcher {
    private final RabbitTemplate rabbitTemplate;

    @Override
    public void dispatch(String orderId) {
        rabbitTemplate.convertAndSend(RabbitNotificationConfig.EXCHANGE,
                RabbitNotificationConfig.ROUTING_KEY, orderId,
                message -> {
                    message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    return message;
                });
    }
}
