package com.ceos.cgv.domain.notification.messaging;

/** 브로커가 메시지를 받아 큐까지 라우팅했다고 확인해 주지 않았을 때 던진다. */
public class NotificationPublishException extends RuntimeException {
    public NotificationPublishException(String message) {
        super(message);
    }

    public NotificationPublishException(String message, Throwable cause) {
        super(message, cause);
    }
}
