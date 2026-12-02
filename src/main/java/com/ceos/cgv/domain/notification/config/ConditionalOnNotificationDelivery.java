package com.ceos.cgv.domain.notification.config;

import org.springframework.context.annotation.Conditional;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * cgv.notification.delivery 가 지정한 전달 방식일 때만 빈을 등록한다.
 * 속성이 없으면 async 로 취급한다. 판정은 NotificationDeliveryMode.resolve 한 곳에서 하므로
 * 같은 설정값에서 async 쪽과 rabbitmq 쪽이 동시에 꺼지거나 켜지는 일이 없다.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Conditional(OnNotificationDeliveryCondition.class)
public @interface ConditionalOnNotificationDelivery {
    NotificationDeliveryMode value();
}
