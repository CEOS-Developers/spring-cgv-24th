package com.ceos.cgv.domain.notification.messaging;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

/**
 * 브로커로 보내는 예매 확정 알림 메시지. 이름과 이메일 같은 개인정보는 담지 않는다.
 * eventId 는 같은 이벤트를 다시 받았을 때 알아보는 키이며 AMQP messageId 로도 실린다.
 * 처리 이력(notification_delivery.event_id)의 열 길이가 36자이므로 정규 UUID 문자열만 받는다.
 * 더 긴 값을 받으면 발송은 끝났는데 이력 저장만 실패해, 같은 메시지가 다시 전달될 때 중복 발송을 막지 못한다.
 * 그래서 발송하기 전인 메시지 생성과 역직렬화 단계에서 거절한다.
 */
@Builder
public record ReservationNotificationMessage(String eventId, Long reservationId, Long userId, Instant confirmedAt) {
    public ReservationNotificationMessage {
        if (eventId == null || eventId.isBlank() || reservationId == null || userId == null || confirmedAt == null) {
            throw new IllegalArgumentException("Notification message needs eventId, reservationId, userId and confirmedAt");
        }
        if (!isCanonicalUuid(eventId)) {
            throw new IllegalArgumentException("Notification eventId must be a canonical lowercase UUID string");
        }
    }

    /** UUID.fromString 은 "1-1-1-1-1" 같은 짧은 표기도 받으므로, 다시 문자열로 만든 값이 같은 경우만 정규 표기로 본다. */
    private static boolean isCanonicalUuid(String value) {
        if (value.length() != 36) {
            return false;
        }
        try {
            return UUID.fromString(value).toString().equals(value);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
