package com.ceos.cgv.domain.notification.config;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory.ConfirmType;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.amqp.autoconfigure.RabbitProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * rabbitmq 전달 방식이 기대는 Spring Boot RabbitMQ 설정이 빠지면 기동에서 실패시킨다.
 *
 * 이 설정들은 application-rabbitmq.yml 에 있다. 프로필 없이 cgv.notification.delivery=rabbitmq 만 주면
 * 이 프로젝트의 outbox 빈은 등록되지만 Boot 는 기본값(confirm 없음, 재시도 꺼짐)으로 동작한다.
 * 그러면 릴레이가 confirm 을 받지 못해 같은 행을 계속 다시 발행하거나 FAILED 로 만들고,
 * 컨슈머는 재시도 없이 바로 거절하며, 라우팅 실패는 조용히 사라진다. 브로커에 연결하기 전에 빠진 설정을 모두 알려 준다.
 *
 * 비밀번호는 값을 읽어 확인만 하고 메시지에 담지 않는다. ${RABBITMQ_PASSWORD} 환경변수가 없으면 Boot 바인더가
 * 해석하지 못한 placeholder 문자열을 그대로 비밀번호로 바인딩하는데, 이 경우 브로커 인증 실패로만 드러나므로 여기서 걸러 낸다.
 */
@Component
@ConditionalOnRabbitmqDelivery
@RequiredArgsConstructor
public class NotificationRabbitSettingsVerifier implements InitializingBean {
    private final RabbitProperties properties;

    @Override
    public void afterPropertiesSet() {
        List<String> problems = problems(properties);
        if (!problems.isEmpty()) {
            throw new IllegalStateException(
                    "cgv.notification.delivery=rabbitmq needs these RabbitMQ settings (the rabbitmq profile sets them): "
                            + String.join("; ", problems));
        }
    }

    /** 빠졌거나 어긋난 설정을 모두 모아 돌려준다. 문제가 없으면 빈 목록이다. */
    static List<String> problems(RabbitProperties properties) {
        List<String> problems = new ArrayList<>();
        if (properties.getPublisherConfirmType() != ConfirmType.CORRELATED) {
            problems.add("spring.rabbitmq.publisher-confirm-type must be correlated but is "
                    + properties.getPublisherConfirmType());
        }
        if (!properties.isPublisherReturns()) {
            problems.add("spring.rabbitmq.publisher-returns must be true");
        }
        if (!Boolean.TRUE.equals(properties.getTemplate().getMandatory())) {
            problems.add("spring.rabbitmq.template.mandatory must be true");
        }
        listenerRetryProblem(properties).ifPresent(problems::add);
        if (!hasRealPassword(properties.getPassword())) {
            problems.add("spring.rabbitmq.password must be a real value (it is blank or an unresolved placeholder; set RABBITMQ_PASSWORD)");
        }
        return problems;
    }

    private static Optional<String> listenerRetryProblem(RabbitProperties properties) {
        RabbitProperties.Listener listener = properties.getListener();
        return switch (listener.getType()) {
            case SIMPLE -> listener.getSimple().getRetry().isEnabled()
                    ? Optional.empty()
                    : Optional.of("spring.rabbitmq.listener.simple.retry.enabled must be true");
            case DIRECT -> listener.getDirect().getRetry().isEnabled()
                    ? Optional.empty()
                    : Optional.of("spring.rabbitmq.listener.direct.retry.enabled must be true");
            case STREAM -> Optional.of("spring.rabbitmq.listener.type must be simple or direct");
        };
    }

    private static boolean hasRealPassword(String password) {
        return password != null && !password.isBlank() && !password.contains("${");
    }
}
