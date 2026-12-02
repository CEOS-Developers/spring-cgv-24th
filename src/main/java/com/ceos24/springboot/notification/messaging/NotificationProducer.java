package com.ceos24.springboot.notification.messaging;

import com.ceos24.springboot.notification.event.PaymentCompletedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@Profile("async-lab")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "cgv.notification.messaging", havingValue = "true")
public class NotificationProducer {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void publish(PaymentCompletedEvent event) {

        try {
            rabbitTemplate.convertAndSend(
                    "",
                    RabbitMqConfig.QUEUE,
                    event.paymentId().toString(),
                    message -> {
                        message.getMessageProperties()
                                .setDeliveryMode(
                                        MessageDeliveryMode.PERSISTENT
                                );
                        return message;
                    }
            );

            log.info("[메시지 발행 요청] paymentId={}, thread={}",
                    event.paymentId(),
                    Thread.currentThread().getName());

        } catch (Exception e) {
            log.error("[메시지 발행 실패] paymentId={}",
                    event.paymentId(), e);
        }
    }
}