package com.ceos.cgv.domain.notification.config;

import com.ceos.cgv.domain.notification.listener.ReservationNotificationAsyncListener;
import com.ceos.cgv.domain.notification.outbox.NotificationOutboxRepository;
import com.ceos.cgv.domain.notification.outbox.NotificationOutboxWriter;
import com.ceos.cgv.domain.notification.sender.NotificationSender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.amqp.autoconfigure.RabbitProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * async 리스너와 rabbitmq 빈이 같은 설정값에서 정확히 하나만 켜지는지 확인한다.
 * 문자열 비교로 판정하면 rabbit-mq 처럼 Boot 바인더는 받아 주는 표기에서 둘 다 꺼져 알림이 조용히 만들어지지 않았다.
 */
class NotificationDeliveryConditionTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(RabbitPropertiesConfiguration.class, ReservationNotificationAsyncListener.class,
                    NotificationOutboxWriter.class, NotificationRabbitSettingsVerifier.class)
            .withBean(NotificationSender.class, () -> mock(NotificationSender.class))
            .withBean(NotificationOutboxRepository.class, () -> mock(NotificationOutboxRepository.class))
            .withBean(ObjectMapper.class, () -> mock(ObjectMapper.class))
            .withBean(Clock.class, Clock::systemUTC)
            // rabbitmq 모드에서 기동 검증기가 통과하도록 필수 설정을 준다. 이 테스트의 관심사는 빈 선택이다.
            .withPropertyValues(
                    "spring.rabbitmq.publisher-confirm-type=correlated",
                    "spring.rabbitmq.publisher-returns=true",
                    "spring.rabbitmq.template.mandatory=true",
                    "spring.rabbitmq.listener.simple.retry.enabled=true",
                    "spring.rabbitmq.password=not-a-real-password");

    @Test
    void 속성이_없으면_async_리스너만_등록된다() {
        runner.run(context -> assertOnlyAsync(context));
    }

    @ParameterizedTest
    @ValueSource(strings = {"async", "ASYNC", "Async"})
    void async_표기는_모두_async_리스너만_등록한다(String value) {
        runner.withPropertyValues("cgv.notification.delivery=" + value).run(context -> assertOnlyAsync(context));
    }

    @ParameterizedTest
    @ValueSource(strings = {"rabbitmq", "RABBITMQ", "RabbitMQ", "rabbit-mq", "rabbit_mq"})
    void rabbitmq_표기는_Boot_바인더와_같이_모두_rabbitmq_빈만_등록한다(String value) {
        runner.withPropertyValues("cgv.notification.delivery=" + value).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(ReservationNotificationAsyncListener.class);
            assertThat(context).hasSingleBean(NotificationOutboxWriter.class);
            assertThat(context).hasSingleBean(NotificationRabbitSettingsVerifier.class);
        });
    }

    @Test
    void 알_수_없는_값은_둘_다_조용히_끄지_않고_기동에_실패한다() {
        runner.withPropertyValues("cgv.notification.delivery=kafka").run(context -> assertThat(context).hasFailed());
    }

    @Test
    void 환경에서_읽은_방식은_NotificationProperties_와_같은_값이다() {
        runner.withPropertyValues("cgv.notification.delivery=rabbit-mq").run(context ->
                assertThat(NotificationDeliveryMode.resolve(context.getEnvironment()))
                        .isEqualTo(NotificationDeliveryMode.RABBITMQ));
        runner.run(context -> assertThat(NotificationDeliveryMode.resolve(context.getEnvironment()))
                .isEqualTo(NotificationDeliveryMode.DEFAULT));
    }

    private static void assertOnlyAsync(org.springframework.boot.test.context.assertj.AssertableApplicationContext context) {
        assertThat(context).hasNotFailed();
        assertThat(context).hasSingleBean(ReservationNotificationAsyncListener.class);
        assertThat(context).doesNotHaveBean(NotificationOutboxWriter.class);
        assertThat(context).doesNotHaveBean(NotificationRabbitSettingsVerifier.class);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(RabbitProperties.class)
    static class RabbitPropertiesConfiguration {
    }
}
