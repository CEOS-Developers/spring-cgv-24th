package com.ceos.cgv.domain.reservation.event;

import java.time.Instant;

/**
 * 결제 승인으로 예매가 PAYMENT_PENDING에서 RESERVED로 바뀐 트랜잭션에서 발행한다.
 * 비동기 처리에서 DB를 다시 읽지 않도록 알림에 필요한 값만 담는다.
 */
public record ReservationConfirmedEvent(Long reservationId, Long userId, Instant confirmedAt) {
}
