package com.ceos.cgv.domain.notification.messaging;

/** 브로커가 메시지를 받아 큐까지 라우팅했다고 확인해 주지 않았을 때 던진다. 실패의 성격을 함께 담는다. */
public class NotificationPublishException extends RuntimeException {
    private final NotificationPublishFailure failure;

    public NotificationPublishException(String message, NotificationPublishFailure failure) {
        super(message);
        this.failure = failure;
    }

    public NotificationPublishException(String message, Throwable cause, NotificationPublishFailure failure) {
        super(message, cause);
        this.failure = failure;
    }

    public NotificationPublishFailure getFailure() {
        return failure;
    }
}
