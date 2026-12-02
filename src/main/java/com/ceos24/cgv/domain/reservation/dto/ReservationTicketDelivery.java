package com.ceos24.cgv.domain.reservation.dto;

import com.ceos24.cgv.domain.reservation.entity.ReservationTicketNotification;

// 선점에 성공한 소비자가 트랜잭션 밖에서 보낼 내용
public record ReservationTicketDelivery(Long notificationId, Long userId, String message, int attempt) {

    public static ReservationTicketDelivery from(ReservationTicketNotification notification) {
        return new ReservationTicketDelivery(notification.getId(), notification.getUser().getId(),
                notification.getMessage(), notification.getAttempts());
    }
}
