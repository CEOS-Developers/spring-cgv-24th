package com.ceos.cgv.domain.notification.support;

import com.ceos.cgv.domain.notification.messaging.NotificationTopology;
import com.ceos.cgv.domain.notification.sender.NotificationSender;
import com.ceos.cgv.support.DatabaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.mockito.Mockito.mockingDetails;

/**
 * 결제 데이터 없이 브로커와 알림 발송만 다루는 rabbitmq 테스트의 공통 준비.
 * 컨텍스트를 클래스 안에서 공유하므로 테스트마다 큐를 비워 앞선 테스트의 메시지를 섞지 않는다.
 */
public abstract class RabbitmqBrokerFixture extends DatabaseIntegrationTest {
    @Autowired protected AmqpAdmin amqpAdmin;
    @Autowired protected RabbitTemplate rabbitTemplate;
    @Autowired protected JdbcTemplate jdbc;
    @MockitoSpyBean protected NotificationSender sender;

    @DynamicPropertySource
    static void brokerProperties(DynamicPropertyRegistry registry) {
        RabbitmqBroker.registerConnection(registry);
    }

    @BeforeEach
    void resetNotificationState() {
        jdbc.update("DELETE FROM notification_delivery");
        jdbc.update("DELETE FROM notification_outbox");
        amqpAdmin.purgeQueue(NotificationTopology.RESERVATION_CONFIRMED_QUEUE);
        amqpAdmin.purgeQueue(NotificationTopology.DEAD_LETTER_QUEUE);
    }

    /** 커밋된 처리 이력 행 수. 컨슈머가 이력을 저장하고 나서야 ack 하므로 이 수가 처리가 끝났다는 증거다. */
    protected int historyRows() {
        return jdbc.queryForObject("SELECT count(*) FROM notification_delivery", Integer.class);
    }

    protected long readyMessages(String queue) {
        return amqpAdmin.getQueueInfo(queue).getMessageCount();
    }

    /** 실제로 호출된 NotificationSender.send 횟수. 재시도로 같은 메시지를 다시 처리한 호출도 센다. */
    protected long sendAttempts() {
        return mockingDetails(sender).getInvocations().stream()
                .filter(invocation -> invocation.getMethod().getName().equals("send")).count();
    }
}
