package com.ceos24.cgv.domain.reservation.service;

import com.ceos24.cgv.domain.reservation.dto.ReservationConfirmedEvent;

// 로컬은 RabbitMQ에 발행하고(ReservationTicketPublisher), 브로커가 없는 운영은 바로 보낸다(ReservationTicketDirectSender).
// notification.transport로 고른다.
public interface ReservationTicketSender {

    void send(ReservationConfirmedEvent event);
}
