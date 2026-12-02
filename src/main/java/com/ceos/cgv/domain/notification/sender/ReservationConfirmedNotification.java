package com.ceos.cgv.domain.notification.sender;

import java.time.Instant;

/** 외부 알림 API로 보낼 예매 확정 알림 내용. 이름과 이메일 같은 개인정보는 담지 않는다. */
public record ReservationConfirmedNotification(Long reservationId, Long userId, Instant confirmedAt) {
}
