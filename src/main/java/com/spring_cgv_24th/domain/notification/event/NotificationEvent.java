package com.spring_cgv_24th.domain.notification.event;

public record NotificationEvent(Type type, long memberId, long referenceId) {

    public NotificationEvent {
        if (type == null || memberId <= 0 || referenceId <= 0) {
            throw new IllegalArgumentException("알림 유형과 대상 ID가 필요합니다.");
        }
    }

    public enum Type {
        STORE_PAYMENT_COMPLETED
    }

    public String eventId() {
        return type + ":" + memberId + ":" + referenceId;
    }
}
