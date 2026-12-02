package com.ceos.cgv.domain.notification.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * cgv.notification.delivery=rabbitmq 일 때만 빈을 등록한다.
 * 속성이 없으면 async 로 취급하므로 브로커 없이 실행하는 기본 경로에는 RabbitMQ 관련 빈이 하나도 생기지 않는다.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@ConditionalOnProperty(prefix = "cgv.notification", name = "delivery", havingValue = "rabbitmq")
public @interface ConditionalOnRabbitmqDelivery {
}
