package com.ceos.cgv.domain.notification.config;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * cgv.notification.delivery 가 rabbitmq 일 때만 이 프로젝트가 정의한 RabbitMQ 빈(토폴로지, 발행자, 컨슈머, outbox, 복구기)을 등록한다.
 * 속성이 없으면 async 로 취급하므로 브로커 없이 실행하는 기본 경로에서는 이 빈들이 생기지 않고 브로커에 연결하지도 않는다.
 *
 * 다만 spring-boot-starter-amqp 가 classpath 에 있으면 Spring Boot 자동 구성이 async 모드에서도
 * CachingConnectionFactory, RabbitTemplate, RabbitAdmin, 리스너 컨테이너 팩터리, RabbitListenerEndpointRegistry 를 만든다.
 * 이 빈들은 연결을 요청받기 전까지 열지 않고 놀고 있을 뿐이다.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@ConditionalOnNotificationDelivery(NotificationDeliveryMode.RABBITMQ)
public @interface ConditionalOnRabbitmqDelivery {
}
