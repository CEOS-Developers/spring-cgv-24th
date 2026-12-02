package com.ceos.cgv.domain.notification.support;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.util.UUID;

/**
 * rabbitmq 태그 테스트가 JVM 안에서 함께 쓰는 일회용 RabbitMQ.
 * 이미지 태그는 compose.rabbitmq.yml 과 같은 값을 쓴다. 호스트 볼륨을 붙이지 않고 재사용하지 않는다.
 * 접속 정보는 컨테이너가 만든 임시 값이며 저장소에 남는 비밀번호는 없다.
 */
public final class RabbitmqBroker {
    public static final String IMAGE = "rabbitmq:4.3.8-management";

    private static final RabbitMQContainer CONTAINER = start();

    private RabbitmqBroker() {
    }

    public static void registerConnection(DynamicPropertyRegistry registry) {
        registry.add("spring.rabbitmq.host", CONTAINER::getHost);
        registry.add("spring.rabbitmq.port", CONTAINER::getAmqpPort);
        registry.add("spring.rabbitmq.username", CONTAINER::getAdminUsername);
        registry.add("spring.rabbitmq.password", CONTAINER::getAdminPassword);
    }

    private static RabbitMQContainer start() {
        RabbitMQContainer rabbit = new RabbitMQContainer(IMAGE)
                .withAdminUser("cgv_test")
                .withAdminPassword(UUID.randomUUID().toString());
        rabbit.start();
        return rabbit;
    }
}
