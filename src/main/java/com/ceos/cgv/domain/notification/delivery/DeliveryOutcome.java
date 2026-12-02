package com.ceos.cgv.domain.notification.delivery;

/** 메시지 하나를 처리한 결과. */
public enum DeliveryOutcome {
    /** 알림을 발송하고 처리 이력을 남겼다. */
    SENT,
    /** 같은 이벤트를 이미 처리해서 발송하지 않았다. */
    DUPLICATE_SKIPPED
}
