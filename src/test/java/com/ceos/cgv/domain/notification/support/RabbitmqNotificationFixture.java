package com.ceos.cgv.domain.notification.support;

import com.ceos.cgv.domain.notification.messaging.NotificationTopology;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** 실제 RabbitMQ 컨테이너에 붙는 알림 테스트의 공통 준비. 테스트마다 큐를 비워 앞선 테스트의 메시지를 섞지 않는다. */
public abstract class RabbitmqNotificationFixture extends NotificationTimingFixture {
    @Autowired protected AmqpAdmin amqpAdmin;

    @DynamicPropertySource
    static void brokerProperties(DynamicPropertyRegistry registry) {
        RabbitmqBroker.registerConnection(registry);
    }

    @BeforeEach
    void purgeNotificationQueues() {
        amqpAdmin.purgeQueue(NotificationTopology.RESERVATION_CONFIRMED_QUEUE);
        amqpAdmin.purgeQueue(NotificationTopology.DEAD_LETTER_QUEUE);
    }

    protected long readyMessages(String queue) {
        return amqpAdmin.getQueueInfo(queue).getMessageCount();
    }
}
