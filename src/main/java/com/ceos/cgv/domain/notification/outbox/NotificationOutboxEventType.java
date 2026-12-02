package com.ceos.cgv.domain.notification.outbox;

/** outbox 에 쌓는 이벤트 종류. 지금은 예매 확정 하나뿐이다. */
public enum NotificationOutboxEventType {
    RESERVATION_CONFIRMED
}
