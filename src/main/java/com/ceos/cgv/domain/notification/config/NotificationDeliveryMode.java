package com.ceos.cgv.domain.notification.config;

import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;

/** 예매 확정 알림을 발송 스레드까지 전달하는 방식. cgv.notification.delivery 값으로 고른다. */
public enum NotificationDeliveryMode {
    /** 커밋 후 알림 전용 스레드 풀에서 바로 발송한다. 브로커가 필요 없고 메모리에만 있다. */
    ASYNC,
    /** outbox와 RabbitMQ를 거쳐 발송한다. */
    RABBITMQ;

    /** 속성이 없을 때의 방식. 브로커 없이 실행하는 기본 경로가 깨지지 않도록 async 다. */
    public static final NotificationDeliveryMode DEFAULT = ASYNC;

    private static final String PROPERTY = "cgv.notification.delivery";

    /**
     * 환경에서 전달 방식을 읽는다. 빈을 고르는 조건은 모두 이 메서드를 거친다.
     * NotificationProperties 와 같은 Binder 로 바인딩하므로 rabbit-mq, RABBITMQ 같은 관대한 표기도 같은 값으로 읽힌다.
     * 문자열 비교(ConditionalOnProperty havingValue)로 판정하면 이런 표기에서 async 쪽과 rabbitmq 쪽이 둘 다 꺼져
     * 알림이 조용히 만들어지지 않는다. 알 수 없는 값은 바인딩 예외로 기동이 실패한다.
     */
    public static NotificationDeliveryMode resolve(Environment environment) {
        return Binder.get(environment).bind(PROPERTY, NotificationDeliveryMode.class).orElse(DEFAULT);
    }
}
