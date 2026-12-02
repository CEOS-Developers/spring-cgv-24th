package com.ceos.cgv.domain.notification.outbox;

/** outbox 행의 발행 상태. */
public enum NotificationOutboxStatus {
    /** 아직 브로커가 받았다고 확인해 주지 않았다. 릴레이가 발행을 시도할 대상이다. */
    PENDING,
    /** 브로커가 받아 큐까지 라우팅했다고 확인했다. */
    PUBLISHED,
    /**
     * 영구 성격의 발행 실패(브로커의 거절, 라우팅 실패, 읽을 수 없는 payload)가 최대 시도 횟수에 이르러 릴레이가 포기했다.
     * 브로커가 내려가 있어서 생긴 실패는 이 상태로 만들지 않는다. 원인을 고친 뒤 사람이 PENDING 으로 되돌려야 다시 발행된다.
     */
    FAILED
}
