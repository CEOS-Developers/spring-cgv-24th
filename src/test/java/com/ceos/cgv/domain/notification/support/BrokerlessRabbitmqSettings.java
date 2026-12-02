package com.ceos.cgv.domain.notification.support;

import org.springframework.test.context.TestPropertySource;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 브로커 없이 cgv.notification.delivery=rabbitmq 로 기동하는 테스트가 NotificationRabbitSettingsVerifier 를 통과하도록
 * application-rabbitmq.yml 의 필수 설정만 옮긴 것이다. 프로필 파일을 통째로 가져오지 않는 이유는 헬스 체크와 스케줄러 같은
 * 나머지 설정이 브로커 없는 테스트에 필요 없기 때문이다. 비밀번호는 브로커가 없으므로 쓰이지 않는 자리 값이다.
 */
@Documented
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@TestPropertySource(properties = {
        "spring.rabbitmq.publisher-confirm-type=correlated",
        "spring.rabbitmq.publisher-returns=true",
        "spring.rabbitmq.template.mandatory=true",
        "spring.rabbitmq.listener.simple.retry.enabled=true",
        "spring.rabbitmq.password=broker-less-test-placeholder"
})
public @interface BrokerlessRabbitmqSettings {
}
