package com.ceos.cgv.domain.notification.support;

import com.ceos.cgv.domain.notification.messaging.ReservationNotificationPublisher;
import com.ceos.cgv.domain.notification.sender.NotificationSender;
import com.ceos.cgv.support.DatabaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * rabbitmq 전달 방식의 DB 쪽 동작(outbox 저장, 릴레이 상태 기록, 중복 방지)을 브로커 없이 H2 로 검증하는 공통 준비.
 * 컨슈머는 만들지 않고 스케줄러도 끄며 브로커 발행자는 목으로 바꾼다. 그래서 Docker 없이 기본 test 태스크에서 실행된다.
 * 컨슈머를 auto-startup=false 로만 막으면 안 된다. Spring 7 테스트는 캐시된 컨텍스트를 멈췄다 다시 start() 하는데
 * 이때 리스너 컨테이너가 auto-startup 과 무관하게 시작되어 로컬 5672 포트로 접속을 시도한다.
 * 기동 검증기를 통과하도록 필수 RabbitMQ 설정은 BrokerlessRabbitmqSettings 로 준다.
 */
@SpringBootTest(properties = {
        "cgv.notification.delivery=rabbitmq",
        "cgv.notification.consumer.enabled=false",
        "cgv.notification.outbox.relay-enabled=false",
        "cgv.notification.outbox.max-attempts=3",
        "cgv.notification.simulated-delay=0ms"
})
@BrokerlessRabbitmqSettings
public abstract class BrokerlessRabbitmqModeFixture extends DatabaseIntegrationTest {
    @Autowired protected JdbcTemplate jdbc;
    @MockitoBean protected ReservationNotificationPublisher publisher;
    @MockitoSpyBean protected NotificationSender sender;

    @BeforeEach
    void resetNotificationTables() {
        jdbc.update("DELETE FROM notification_delivery");
        jdbc.update("DELETE FROM notification_outbox");
    }

    protected int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }
}
