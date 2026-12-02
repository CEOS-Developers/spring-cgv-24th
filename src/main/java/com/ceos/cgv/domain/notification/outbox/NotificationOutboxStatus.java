package com.ceos.cgv.domain.notification.outbox;

/** outbox 행의 발행 상태. */
public enum NotificationOutboxStatus {
    /** 아직 브로커가 받았다고 확인해 주지 않았다. 릴레이가 발행을 시도할 대상이다. */
    PENDING,
    /** 브로커가 받아 큐까지 라우팅했다고 확인했다. */
    PUBLISHED,
    /** 최대 시도 횟수를 넘겨 릴레이가 포기했다. 원인을 고친 뒤 사람이 PENDING 으로 되돌려야 다시 발행된다. */
    FAILED
}
