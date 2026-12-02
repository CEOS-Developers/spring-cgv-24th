package com.ceos.cgv.domain.notification.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory.ConfirmType;
import org.springframework.boot.amqp.autoconfigure.RabbitProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** rabbitmq 모드가 기대는 RabbitMQ 설정이 빠지면 브로커에 연결하기 전에 기동이 실패하는지 확인한다. */
class NotificationRabbitSettingsVerifierTest {
    private static final String[] VALID_SETTINGS = {
            "cgv.notification.delivery=rabbitmq",
            "spring.rabbitmq.publisher-confirm-type=correlated",
            "spring.rabbitmq.publisher-returns=true",
            "spring.rabbitmq.template.mandatory=true",
            "spring.rabbitmq.listener.simple.retry.enabled=true",
            "spring.rabbitmq.password=not-a-real-password"
    };

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(RabbitPropertiesConfiguration.class, NotificationRabbitSettingsVerifier.class);

    @Test
    void 필수_설정이_모두_있으면_문제가_없다() {
        assertThat(NotificationRabbitSettingsVerifier.problems(validProperties())).isEmpty();
    }

    @Test
    void 설정_하나가_빠지면_그_설정만_문제로_알려_준다() {
        RabbitProperties noConfirm = validProperties();
        noConfirm.setPublisherConfirmType(ConfirmType.SIMPLE);
        assertThat(NotificationRabbitSettingsVerifier.problems(noConfirm))
                .singleElement().asString().contains("publisher-confirm-type").contains("SIMPLE");

        RabbitProperties noReturns = validProperties();
        noReturns.setPublisherReturns(false);
        assertThat(NotificationRabbitSettingsVerifier.problems(noReturns))
                .singleElement().asString().contains("publisher-returns");

        RabbitProperties noMandatory = validProperties();
        noMandatory.getTemplate().setMandatory(null);
        assertThat(NotificationRabbitSettingsVerifier.problems(noMandatory))
                .singleElement().asString().contains("template.mandatory");

        RabbitProperties noRetry = validProperties();
        noRetry.getListener().getSimple().getRetry().setEnabled(false);
        assertThat(NotificationRabbitSettingsVerifier.problems(noRetry))
                .singleElement().asString().contains("listener.simple.retry.enabled");
    }

    @Test
    void 비밀번호가_비었거나_해석되지_않은_placeholder_이면_문제로_본다() {
        for (String password : new String[]{null, "", "  ", "${RABBITMQ_PASSWORD}"}) {
            RabbitProperties properties = validProperties();
            properties.setPassword(password);

            assertThat(NotificationRabbitSettingsVerifier.problems(properties))
                    .as("password=%s", password)
                    .singleElement().asString().contains("spring.rabbitmq.password");
        }
    }

    @Test
    void 컨테이너_종류가_direct_이면_direct_재시도를_확인한다() {
        RabbitProperties properties = validProperties();
        properties.getListener().setType(RabbitProperties.ContainerType.DIRECT);

        assertThat(NotificationRabbitSettingsVerifier.problems(properties))
                .singleElement().asString().contains("listener.direct.retry.enabled");
    }

    @Test
    void 프로필_없이_delivery_만_rabbitmq_로_주면_빠진_설정을_모두_담아_기동에_실패한다() {
        runner.withPropertyValues("cgv.notification.delivery=rabbitmq", "spring.rabbitmq.password=")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).rootCause()
                            .isInstanceOf(IllegalStateException.class)
                            .message()
                            .contains("publisher-confirm-type")
                            .contains("publisher-returns")
                            .contains("template.mandatory")
                            .contains("listener.simple.retry.enabled")
                            .contains("spring.rabbitmq.password");
                });
    }

    @Test
    void 환경변수가_없어_placeholder_가_그대로_바인딩된_비밀번호는_값을_노출하지_않고_기동에_실패한다() {
        runner.withPropertyValues(VALID_SETTINGS)
                .withPropertyValues("spring.rabbitmq.password=${CGV_TEST_UNSET_RABBITMQ_PASSWORD}")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).rootCause()
                            .isInstanceOf(IllegalStateException.class)
                            .message()
                            .contains("spring.rabbitmq.password")
                            .doesNotContain("CGV_TEST_UNSET_RABBITMQ_PASSWORD")
                            .doesNotContain("publisher-confirm-type");
                });
    }

    @Test
    void 필수_설정이_모두_있으면_기동하고_async_모드에서는_검증하지_않는다() {
        runner.withPropertyValues(VALID_SETTINGS).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(NotificationRabbitSettingsVerifier.class);
        });
        // async 모드는 RabbitMQ 설정이 없어도 된다. 검증기가 아예 만들어지지 않는다.
        runner.withPropertyValues("cgv.notification.delivery=async").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(NotificationRabbitSettingsVerifier.class);
        });
    }

    @Test
    void 실제_rabbitmq_프로필_파일은_비밀번호만_주면_검증기를_통과하고_주지_않으면_비밀번호만_걸린다() {
        ApplicationContextRunner profileRunner = runner
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.config.name=application-rabbitmq");

        profileRunner.withPropertyValues("RABBITMQ_PASSWORD=not-a-real-password").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(NotificationRabbitSettingsVerifier.class);
        });
        // RABBITMQ_PASSWORD 가 없으면 ${RABBITMQ_PASSWORD} 문자열이 그대로 비밀번호로 바인딩된다.
        profileRunner.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause()
                    .isInstanceOf(IllegalStateException.class)
                    .message()
                    .contains("spring.rabbitmq.password")
                    .doesNotContain("publisher-confirm-type")
                    .doesNotContain("listener.simple.retry");
        });
    }

    private static RabbitProperties validProperties() {
        RabbitProperties properties = new RabbitProperties();
        properties.setPublisherConfirmType(ConfirmType.CORRELATED);
        properties.setPublisherReturns(true);
        properties.getTemplate().setMandatory(true);
        properties.getListener().getSimple().getRetry().setEnabled(true);
        properties.setPassword("not-a-real-password");
        return properties;
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(RabbitProperties.class)
    static class RabbitPropertiesConfiguration {
    }
}
