package com.ceos.cgv.domain.notification.support;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * RabbitMQ 전달 방식 테스트. 기본 test 태스크에서는 제외되고 rabbitmqTest 로만 실행된다.
 *
 * rabbitmq 프로필을 켜면 DatabaseIntegrationTest 의 프로필 검증(test 하나만)과 충돌하므로
 * 같은 프로필 파일을 spring.config.import 로 읽어 운영 설정(재시도, confirm, prefetch)을 그대로 검증한다.
 * 컨텍스트가 캐시에 남으면 서로 다른 컨텍스트의 컨슈머가 같은 큐를 두고 경쟁하므로 클래스마다 컨텍스트를 닫는다.
 */
@Documented
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Tag("rabbitmq")
@SpringBootTest(properties = {
        "spring.config.import=classpath:application-rabbitmq.yml",
        "cgv.notification.delivery=rabbitmq",
        // 운영 기본은 1초이며 테스트는 릴레이 지연이 결과 시간을 흐리지 않도록 짧게 둔다.
        "cgv.notification.outbox.relay-delay=200ms"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
public @interface RabbitmqIntegrationTest {
}
