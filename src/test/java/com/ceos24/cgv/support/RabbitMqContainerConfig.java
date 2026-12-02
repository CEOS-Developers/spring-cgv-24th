package com.ceos24.cgv.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.rabbitmq.RabbitMQContainer;

// 큐 선언·ack·재배달·DLQ는 브로커가 있어야 확인된다. 메시징 테스트만 이 설정을 가져와 실제 RabbitMQ에서 돌린다.
@TestConfiguration(proxyBeanMethods = false)
public class RabbitMqContainerConfig {

    @Bean
    @ServiceConnection
    RabbitMQContainer rabbitMqContainer() {
        // docker-compose.yml과 같은 버전
        return new RabbitMQContainer("rabbitmq:4.1-management");
    }
}
