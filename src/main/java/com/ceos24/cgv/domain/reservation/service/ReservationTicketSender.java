package com.ceos24.cgv.domain.reservation.service;

// 로컬은 RabbitMQ에 발행하고(ReservationTicketPublisher), 브로커가 없는 운영은 바로 보낸다(ReservationTicketDirectSender).
// notification.transport로 고른다. 커밋 직후 즉시 발행과 아웃박스 릴레이가 같은 구현을 쓴다.
public interface ReservationTicketSender {

    void send(Long notificationId);
}
