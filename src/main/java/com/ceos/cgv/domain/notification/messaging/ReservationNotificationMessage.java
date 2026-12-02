package com.ceos.cgv.domain.notification.messaging;

import lombok.Builder;

import java.time.Instant;

/**
 * 브로커로 보내는 예매 확정 알림 메시지. 이름과 이메일 같은 개인정보는 담지 않는다.
 * eventId 는 같은 이벤트를 다시 받았을 때 알아보는 키이며 AMQP messageId 로도 실린다.
 */
@Builder
public record ReservationNotificationMessage(String eventId, Long reservationId, Long userId, Instant confirmedAt) {
    public ReservationNotificationMessage {
        if (eventId == null || eventId.isBlank() || reservationId == null || userId == null || confirmedAt == null) {
            throw new IllegalArgumentException("Notification message needs eventId, reservationId, userId and confirmedAt");
        }
    }
}
