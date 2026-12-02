package com.ceos.cgv.domain.notification.delivery;

/**
 * 메시지 하나를 처리한 결과. 어느 경우든 메시지는 ack 된다.
 * 발송 뒤의 이력 저장 실패는 재시도나 dead letter 로 보내지 않는다. 이미 나간 알림을 다시 보내거나 실패로 처리하게 되기 때문이다.
 */
public enum DeliveryOutcome {
    /** 알림을 발송하고 처리 이력도 남겼다. */
    SENT,
    /** 발송하기 전에 같은 이벤트의 이력이 이미 있어서 발송하지 않았다. */
    SKIPPED_DUPLICATE,
    /**
     * 알림을 발송했지만 이력 저장이 유니크 제약에 걸렸고 같은 이벤트의 이력이 실제로 있다.
     * 다른 곳이 먼저 기록한 것이므로 이력은 남아 있다. 다만 이쪽도 발송했으므로 알림이 두 번 나갔을 수 있다.
     */
    SENT_HISTORY_CONFLICT,
    /**
     * 알림을 발송했지만 이력을 저장하지 못했다. 같은 메시지가 다시 전달되면 한 번 더 발송될 수 있다.
     * 운영자가 로그(notification_sent_unrecorded)로 알아야 하는 경우다.
     */
    SENT_UNRECORDED
}
