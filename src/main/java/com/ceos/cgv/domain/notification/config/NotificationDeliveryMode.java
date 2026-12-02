package com.ceos.cgv.domain.notification.config;

/** 예매 확정 알림을 발송 스레드까지 전달하는 방식. cgv.notification.delivery 값으로 고른다. */
public enum NotificationDeliveryMode {
    /** 커밋 후 알림 전용 스레드 풀에서 바로 발송한다. 브로커가 필요 없고 메모리에만 있다. */
    ASYNC,
    /** outbox와 RabbitMQ를 거쳐 발송한다. */
    RABBITMQ
}
